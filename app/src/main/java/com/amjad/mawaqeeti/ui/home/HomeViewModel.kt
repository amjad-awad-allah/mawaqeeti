package com.amjad.mawaqeeti.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.local.SavedLocation
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.notification.PrayerAlarmManager
import com.amjad.mawaqeeti.notification.PrayerRefreshWorker
import com.amjad.mawaqeeti.util.Adhkar
import com.amjad.mawaqeeti.util.DhikrNow
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.IqamaCountdown
import com.amjad.mawaqeeti.util.NetworkStatus
import com.amjad.mawaqeeti.util.NextPrayer
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.util.Ramadan
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.RamadanTimes
import com.amjad.mawaqeeti.util.TimesNotice
import com.amjad.mawaqeeti.util.TimesStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

/** Alarms are not rescheduled for every change here. See [PrayerAlarmManager] for when they are. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    private val alarms: PrayerAlarmManager,
    private val network: NetworkStatus,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    /** See [DataStoreManager.displayBackground]. Null until it is read, so that no wrong one is drawn. */
    val displayBackground: StateFlow<String?> =
        dataStore.displayBackground.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun nextDisplayBackground() {
        viewModelScope.launch { dataStore.nextDisplayBackground() }
    }

    /** Null until everything is read once. */
    private var facts: HomeFacts? = null

    init {
        observeFacts()
        refreshOnChange()
        startTimer()
    }

    private fun observeFacts() {
        viewModelScope.launch {
            homeFacts(dataStore, network).collect {
                val cameOnline = it.online && facts?.online == false
                facts = it
                updateState()
                if (cameOnline) PrayerRefreshWorker.enqueueNow(context)
            }
        }
    }

    private fun updateState() {
        _uiState.value = facts?.stateAt(LocalDateTime.now()) ?: return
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

    /** Every second, because the next prayer, the iqama and the day change without any new data. */
    private fun startTimer() {
        viewModelScope.launch {
            var day = LocalDate.now()
            while (true) {
                updateState()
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
}

/** Everything the home screen, the display mode and the screensaver are worked out from. */
fun homeFacts(dataStore: DataStoreManager, network: NetworkStatus): Flow<HomeFacts> = combine(
    dataStore.storedTimes,
    combine(dataStore.location, dataStore.effectiveMethod, ::Pair),
    combine(dataStore.languageCode, dataStore.lavaPerformanceMode, dataStore.ramadanMode, ::Triple),
    network.online,
    combine(dataStore.iqamaMinutes, dataStore.adhkar, ::Pair)
) { times, (location, method), (language, lavaMode, ramadanMode), online, (iqamaMinutes, adhkar) ->
    HomeFacts(times, location, method, language, lavaMode, online, ramadanMode, iqamaMinutes, adhkar)
}

data class HomeFacts(
    val storedTimes: StoredTimes,
    val location: SavedLocation,
    /** The calculation method to ask the API for. */
    val method: Int,
    val language: String,
    val lavaMode: String,
    val online: Boolean,
    val ramadanMode: RamadanMode,
    val iqamaMinutes: Map<String, Int>,
    val adhkar: Set<DhikrKind>
) {
    fun stateAt(now: LocalDateTime): HomeUiState {
        val today = now.toLocalDate()
        val times = storedTimes.asOf(today)
        val prayers = times.on(today)?.prayers.orEmpty()
        val next = PrayerCalculator.nextPrayer(times, now)
        val notice = TimesStatus.notice(times, today, location, method, online)
        // Without internet, and until the times of a new day are fetched, they are still close enough
        val isRightTime = when (notice) {
            null, TimesNotice.OFFLINE, TimesNotice.OLD, TimesNotice.VERY_OLD, TimesNotice.CLOCKS_CHANGED -> true
            else -> false
        }
        return HomeUiState(
            prayers = PrayerCalculator.withNext(prayers, next),
            nextPrayer = next,
            timeLeft = next?.let { PrayerCalculator.countdown(now, it.at) }.orEmpty(),
            lavaMode = lavaMode,
            cityName = location.cityName(language),
            notice = notice,
            online = online,
            timesCity = times.city,
            lastFetchAt = times.fetchedAt,
            rightUntil = times.lastDate?.let(LocalDate::parse)?.takeIf { it > today },
            sunrise = times.timings?.Sunrise,
            ramadan = times.timings
                ?.takeIf { Ramadan.isActive(ramadanMode, today) }
                ?.let { Ramadan.times(it, times.offsets) },
            iqama = Iqama.countdown(prayers, iqamaMinutes, now.toLocalTime()),
            dhikr = Adhkar.at(
                now.toLocalTime(), if (isRightTime) prayers else emptyList(), times.timings?.Sunrise, iqamaMinutes, adhkar
            )
        )
    }
}

data class HomeUiState(
    val prayers: List<PrayerTime> = emptyList(),
    val nextPrayer: NextPrayer? = null,
    /** Empty when there is no [nextPrayer]. */
    val timeLeft: String = "",
    // The light one until the stored choice is read, so weak devices never load the heavy one
    val lavaMode: String = "BATTERY_SAVER",
    val cityName: String = "",
    val notice: TimesNotice? = null,
    val online: Boolean = true,
    val timesCity: String? = null,
    val lastFetchAt: Long? = null,
    /** The last day whose times are stored. Null if there is none after today. */
    val rightUntil: LocalDate? = null,
    val sunrise: String? = null,
    /** Only set while the Ramadan times should show. */
    val ramadan: RamadanTimes? = null,
    val iqama: IqamaCountdown? = null,
    /** Null when the user turned the adhkar for this time off. */
    val dhikr: DhikrNow? = null
)
