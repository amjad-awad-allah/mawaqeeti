package com.amjad.mawaqeeti.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.notification.NotificationScheduler
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.util.PrayerMapper
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.amjad.mawaqeeti.widget.PrayerWidget
import dagger.hilt.android.qualifiers.ApplicationContext

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    private val scheduler: NotificationScheduler,
    private val gson: Gson,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<HomeEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    init {
        observeData()
        startTimer()
    }

    sealed class HomeEvent {
        data class ShowSnackbar(val message: String) : HomeEvent()
    }

    private fun observeData() {
        // Streak fields removed — feature deleted.
        // Alarms are NOT rescheduled here. Scheduling happens only on:
        //   • App launch (SplashViewModel)
        //   • Device boot (BootReceiver)
        // Rescheduling on every DataStore change was causing alarm duplication
        // and battery drain, especially in Doze mode.
        combine(
            dataStore.prayerTimesJson,
            dataStore.prayerStates,
            dataStore.nextDayFajrTime,
            dataStore.lavaPerformanceMode,
            dataStore.fajrOffset,
            dataStore.dhuhrOffset,
            dataStore.asrOffset,
            dataStore.maghribOffset,
            dataStore.ishaOffset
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
                val timings    = gson.fromJson(json, Timings::class.java)
                // PrayerMapper is the single source of truth for prayer list construction
                val prayerList = PrayerMapper.build(timings, offsets, states)

                val (next, isNextDay) = PrayerCalculator.findNextPrayer(prayerList, nextFajr)
                val progress          = PrayerCalculator.getProgress(states)

                _uiState.update {
                    it.copy(
                        prayers      = prayerList,
                        nextPrayer   = next,
                        isNextDay    = isNextDay,
                        progressCount = progress,
                        lavaMode     = lavaMode
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    private fun startTimer() {
        viewModelScope.launch {
            while (true) {
                val state = _uiState.value
                state.nextPrayer?.let { next ->
                    val remaining = PrayerCalculator.calculateTimeRemaining(next.time, state.isNextDay)
                    _uiState.update { it.copy(timeLeft = remaining) }
                }
                delay(1000)
            }
        }
    }

    fun togglePrayer(prayerKey: String, isPrayed: Boolean) {
        viewModelScope.launch {
            // prayerKey is already the stable English key (Fajr, Dhuhr, etc.)
            dataStore.setPrayerPrayed(prayerKey, isPrayed)

            // Update the widget immediately to reflect the new prayed state
            val manager  = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(PrayerWidget::class.java)
            glanceIds.forEach { id -> PrayerWidget().update(context, id) }

            if (isPrayed) {
                // Cancel pending alarms for this prayer — no longer needed
                scheduler.cancelAlarmsForPrayer(prayerKey)
                val langCode = dataStore.languageCode.first()
                val localizedContext = com.amjad.mawaqeeti.util.LocaleUtils.applyLanguage(context, langCode)
                val localizedPrayerName = com.amjad.mawaqeeti.util.LocaleUtils.getPrayerDisplayName(localizedContext, prayerKey)
                val message = localizedContext.getString(com.amjad.mawaqeeti.R.string.prayer_accepted, localizedPrayerName)
                _eventFlow.emit(HomeEvent.ShowSnackbar(message))
            } else {
                // Un-marking a prayer: reschedule its alarms
                val updatedPrayers = uiState.value.prayers.map {
                    if (it.key == prayerKey) it.copy(isPrayed = false) else it
                }
                scheduler.scheduleAlarmsForPrayers(updatedPrayers)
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
    val timeLeft: String = "00:00:00",
    val progressCount: Int = 0,
    // streak and bestStreak removed — feature deleted
    val lavaMode: String = "BALANCED",
    val showCompletionOverlay: Boolean = false
)
