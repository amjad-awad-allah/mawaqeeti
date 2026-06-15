package com.amjad.mawaqeeti.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.data.repository.PrayerRepository
import com.amjad.mawaqeeti.notification.NotificationScheduler
import com.amjad.mawaqeeti.util.PrayerMapper
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Handles app initialization on every cold start:
 *  1. Refresh prayer times if today's data is not yet cached (with retry).
 *  2. Schedule alarms for the current day.
 *  3. Signal that the app is ready to navigate to Home.
 *
 * Streak logic has been fully removed — feature deleted.
 */
@HiltViewModel
class SplashViewModel @Inject constructor(
    private val repository: PrayerRepository,
    private val dataStore: DataStoreManager,
    private val scheduler: NotificationScheduler,
    private val gson: Gson
) : ViewModel() {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady

    init {
        initializeApp()
    }

    private fun initializeApp() {
        viewModelScope.launch {
            // 1. Refresh prayer times from network if stale (retry built in)
            repository.refreshPrayerTimesIfNecessary()

            // 2. Schedule alarms for today using the freshly fetched times
            scheduleAlarmsForToday()

            // 3. Mark app as ready → navigate to HomeScreen
            _isReady.value = true
        }
    }

    /**
     * Reads cached prayer times and offsets, builds the prayer list via
     * [PrayerMapper], then schedules alarms through [NotificationScheduler].
     *
     * This is the only place alarms are scheduled on app launch — keeping
     * alarm scheduling decoupled from reactive DataStore observations.
     */
    private suspend fun scheduleAlarmsForToday() {
        val json = dataStore.prayerTimesJson.first() ?: return
        val states = dataStore.prayerStates.first()

        val offsets = PrayerMapper.buildOffsets(
            fajr    = dataStore.fajrOffset.first(),
            dhuhr   = dataStore.dhuhrOffset.first(),
            asr     = dataStore.asrOffset.first(),
            maghrib = dataStore.maghribOffset.first(),
            isha    = dataStore.ishaOffset.first()
        )

        val timings    = gson.fromJson(json, Timings::class.java)
        val prayerList = PrayerMapper.build(timings, offsets, states)

        scheduler.scheduleAlarmsForPrayers(prayerList)
    }
}
