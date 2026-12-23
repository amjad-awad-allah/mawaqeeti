package com.amjad.mawaqeeti.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.local.SavedLocation
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.notification.AlarmPlanner
import com.amjad.mawaqeeti.notification.PrayerAlarmManager
import com.amjad.mawaqeeti.notification.PrayerRefreshWorker
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.IqamaCountdown
import com.amjad.mawaqeeti.util.NetworkStatus
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.util.Ramadan
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.RamadanTimes
import com.amjad.mawaqeeti.util.TimesNotice
import com.amjad.mawaqeeti.util.TimesStatus
import com.amjad.mawaqeeti.util.PrayerMapper
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.amjad.mawaqeeti.widget.PrayerWidget
import dagger.hilt.android.qualifiers.ApplicationContext

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    private val alarms: PrayerAlarmManager,
    private val gson: Gson,
    private val network: NetworkStatus,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<HomeEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    init {
        observeData()
        observeStatus()
        refreshOnChange()
        startTimer()
    }

    sealed class HomeEvent {
        data class ShowSnackbar(val message: String) : HomeEvent()
    }

    private fun observeData() {
        // Streak fields removed — feature deleted.
        // Alarms are NOT rescheduled here. See PrayerAlarmManager for when they are.
        combine(
            dataStore.prayerTimesJson,
            dataStore.prayerStates,
            dataStore.nextDayFajrTime,
            dataStore.lavaPerformanceMode,
            dataStore.fajrOffset,
            dataStore.dhuhrOffset,
            dataStore.asrOffset,
            dataStore.maghribOffset,
            dataStore.ishaOffset,
            dataStore.lastUpdateDate
        ) { args ->
            val json     = args[0] as String?
            val states   = @Suppress("UNCHECKED_CAST") (args[1] as Map<String, Boolean>)
            val nextFajr = args[2] as String?
            val lavaMode = args[3] as String

            val offsets = PrayerMapper.buildOffsets(
                fajr    = args[4] as Int,
                dhuhr   = args[5] as Int,
                asr     = args[6] as Int,
                maghrib = args[7] as Int,
                isha    = args[8] as Int
            )

            if (json != null) {
                val timings    = AlarmPlanner.timingsForToday(
                    stored = gson.fromJson(json, Timings::class.java),
                    nextDayFajr = nextFajr,
                    storedForToday = args[9] == LocalDate.now().toString()
                )
                // PrayerMapper is the single source of truth for prayer list construction
                val prayerList = PrayerMapper.build(timings, offsets, states)

                val tomorrowFajr = nextFajr?.let {
                    PrayerCalculator.applyOffsets(it, offsets["Fajr"] ?: 0)
                }
                val (next, isNextDay) = PrayerCalculator.findNextPrayer(prayerList, tomorrowFajr)
                val progress          = PrayerCalculator.getProgress(states)

                _uiState.update {
                    it.copy(
                        prayers      = prayerList,
                        nextPrayer   = next,
                        isNextDay    = isNextDay,
                        tomorrowFajr = tomorrowFajr,
                        timeLeft     = PrayerCalculator.calculateTimeRemaining(next.time, isNextDay),
                        progressCount = progress,
                        lavaMode     = lavaMode
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    /** Everything the city name, notices, iqama and Ramadan lines are worked out from. */
    private class Facts(
        val timings: Timings?,
        val offsets: Map<String, Int>,
        val storedDate: String?,
        val timesCity: String?,
        val lastFetchAt: Long?,
        val location: SavedLocation,
        val language: String,
        val online: Boolean,
        val ramadanMode: RamadanMode,
        val iqamaMinutes: Map<String, Int>
    )

    private var facts: Facts? = null

    private fun observeStatus() {
        val stored = combine(
            dataStore.prayerTimesJson, dataStore.prayerOffsets, dataStore.lastUpdateDate,
            dataStore.timesCity, dataStore.lastFetchAt
        ) { json, offsets, date, city, fetchedAt ->
            Facts(
                json?.let { gson.fromJson(it, Timings::class.java) }, offsets, date, city, fetchedAt,
                SavedLocation("", null, "", null, null, null), "en", true, RamadanMode.AUTO, emptyMap()
            )
        }
        combine(
            stored,
            combine(dataStore.location, dataStore.languageCode, ::Pair),
            network.online,
            dataStore.ramadanMode,
            dataStore.iqamaMinutes
        ) { times, (location, language), online, ramadanMode, iqama ->
            Facts(
                times.timings, times.offsets, times.storedDate, times.timesCity, times.lastFetchAt,
                location, language, online, ramadanMode, iqama
            )
        }.onEach {
            val cameOnline = it.online && facts?.online == false
            facts = it
            updateStatus()
            if (cameOnline) PrayerRefreshWorker.enqueueNow(context)
        }.launchIn(viewModelScope)
    }

    /**
     * Fetches the times for a new city or method right away. PrayerRefreshWorker does this too,
     * but the system can delay it, and only starts it once it is sure there is internet.
     */
    private fun refreshOnChange() {
        viewModelScope.launch {
            combine(dataStore.location, dataStore.effectiveMethod, ::Pair)
                .distinctUntilChanged()
                .collectLatest { alarms.refreshAndReschedule() }
        }
    }

    /** Runs every second too, because the day and the iqama change without any new data. */
    private fun updateStatus() {
        val known = facts ?: return
        val today = LocalDate.now()
        _uiState.update { state ->
            state.copy(
                cityName = known.location.cityName(known.language),
                timesCity = known.timesCity,
                lastFetchAt = known.lastFetchAt,
                notice = TimesStatus.notice(
                    hasTimes = known.timings != null,
                    storedDate = known.storedDate,
                    today = today,
                    timesCity = known.timesCity,
                    selectedCity = known.location.city,
                    online = known.online
                ),
                sunrise = known.timings?.Sunrise,
                ramadan = known.timings
                    ?.takeIf { Ramadan.isActive(known.ramadanMode, today) }
                    ?.let { Ramadan.times(it, known.offsets) },
                iqama = Iqama.countdown(state.prayers, known.iqamaMinutes, LocalTime.now())
            )
        }
    }

    private fun startTimer() {
        viewModelScope.launch {
            var day = LocalDate.now()
            while (true) {
                // Look the next prayer up every second, so the countdown moves on to the
                // following prayer by itself once a prayer time is reached
                _uiState.update { state ->
                    if (state.prayers.isEmpty()) return@update state
                    val (next, isNextDay) =
                        PrayerCalculator.findNextPrayer(state.prayers, state.tomorrowFajr)
                    state.copy(
                        nextPrayer = next,
                        isNextDay = isNextDay,
                        timeLeft = PrayerCalculator.calculateTimeRemaining(next.time, isNextDay)
                    )
                }
                updateStatus()
                // The app can stay open for days on a TV
                val today = LocalDate.now()
                if (today != day) {
                    day = today
                    PrayerRefreshWorker.enqueueNow(context)
                }
                delay(1000)
            }
        }
    }

    fun togglePrayer(prayerKey: String, isPrayed: Boolean) {
        viewModelScope.launch {
            // prayerKey is already the stable English key (Fajr, Dhuhr, etc.)
            dataStore.setPrayerPrayed(prayerKey, isPrayed)

            // Marking a prayer skips the rest of today's alarms for it; un-marking restores them
            alarms.rescheduleFromCache()

            // Update the widget immediately to reflect the new prayed state
            val manager  = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(PrayerWidget::class.java)
            glanceIds.forEach { id -> PrayerWidget().update(context, id) }

            if (isPrayed) {
                val langCode = dataStore.languageCode.first()
                val localizedContext = com.amjad.mawaqeeti.util.LocaleUtils.applyLanguage(context, langCode)
                val localizedPrayerName = com.amjad.mawaqeeti.util.LocaleUtils.getPrayerDisplayName(localizedContext, prayerKey)
                val message = localizedContext.getString(com.amjad.mawaqeeti.R.string.prayer_accepted, localizedPrayerName)
                _eventFlow.emit(HomeEvent.ShowSnackbar(message))
            }

            // Show completion overlay when all 5 prayers are marked
            val allPrayed = uiState.value.prayers
                .map { if (it.key == prayerKey) isPrayed else it.isPrayed }
                .all { it }
            _uiState.update { it.copy(showCompletionOverlay = allPrayed) }
        }
    }

    fun dismissCompletionOverlay() {
        _uiState.update { it.copy(showCompletionOverlay = false) }
    }
}

data class HomeUiState(
    val prayers: List<PrayerTime> = emptyList(),
    val nextPrayer: PrayerTime? = null,
    val isNextDay: Boolean = false,
    val tomorrowFajr: String? = null,
    val timeLeft: String = "00:00:00",
    val progressCount: Int = 0,
    // streak and bestStreak removed — feature deleted
    // The light one until the stored choice is read, so weak devices never load the heavy one
    val lavaMode: String = "BATTERY_SAVER",
    val showCompletionOverlay: Boolean = false,
    val cityName: String = "",
    val notice: TimesNotice? = null,
    val timesCity: String? = null,
    val lastFetchAt: Long? = null,
    val sunrise: String? = null,
    /** Only set while the Ramadan times should show. */
    val ramadan: RamadanTimes? = null,
    val iqama: IqamaCountdown? = null
)
