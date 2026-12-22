package com.amjad.mawaqeeti.ui.splash

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.notification.PrayerAlarmManager
import com.amjad.mawaqeeti.notification.PrayerRefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Handles app initialization on every cold start:
 *  1. Refresh prayer times if today's data is not yet cached (with retry).
 *  2. Schedule the upcoming alarms.
 *  3. Signal that the app is ready to navigate to Home.
 *
 * Streak logic has been fully removed — feature deleted.
 */
@HiltViewModel
class SplashViewModel @Inject constructor(
    private val alarms: PrayerAlarmManager,
    dataStore: DataStoreManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady

    val backgroundMode: StateFlow<String> = dataStore.lavaPerformanceMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, "BATTERY_SAVER")

    init {
        initializeApp()
    }

    private fun initializeApp() {
        viewModelScope.launch {
            // 1. Refresh prayer times if stale, then schedule the alarms. Without internet the
            //    app must still open quickly, so a slow fetch goes on in the background.
            val fresh = withTimeoutOrNull(MAX_WAIT_MS) { alarms.refreshAndReschedule() } ?: false
            if (!fresh) {
                alarms.rescheduleFromCache()
                PrayerRefreshWorker.enqueueNow(context)
            }

            // 2. Mark app as ready → navigate to HomeScreen
            _isReady.value = true
        }
    }

    private companion object {
        const val MAX_WAIT_MS = 4_000L
    }
}
