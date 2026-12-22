package com.amjad.mawaqeeti.service

import android.content.Context
import android.os.PowerManager
import android.service.dreams.DreamService
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.repository.PrayerRepository
import com.amjad.mawaqeeti.ui.screensaver.PrayerScreensaver
import com.amjad.mawaqeeti.ui.screensaver.ScreensaverState
import com.amjad.mawaqeeti.ui.screensaver.screensaverState
import com.google.gson.Gson
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * System screensaver that shows the clock and today's prayer times.
 *
 * The content is drawn inside the dream window itself. Launching an Activity from
 * here would end the dream immediately, and newer Android versions may block it.
 *
 * A DreamService is not a LifecycleOwner, so it provides the owners Compose needs.
 */
@AndroidEntryPoint
class PrayerScreensaverDreamService : DreamService(), LifecycleOwner, SavedStateRegistryOwner {

    @Inject lateinit var dataStore: DataStoreManager
    @Inject lateinit var repository: PrayerRepository
    @Inject lateinit var gson: Gson

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false // Any remote key closes the screensaver
        isFullscreen = true

        window.decorView.setViewTreeLifecycleOwner(this)
        window.decorView.setViewTreeSavedStateRegistryOwner(this)

        val stateFlow = dataStore.screensaverState(gson)
        setContentView(ComposeView(this).apply {
            setContent {
                val state by stateFlow.collectAsState(initial = ScreensaverState())
                PrayerScreensaver(state = state, onPrayerTime = ::endForPrayer)
            }
        })
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED

        // The screensaver can stay on for days, so it has to pick up each new day itself.
        // The repository returns immediately when today's times are already stored.
        lifecycleScope.launch {
            while (true) {
                repository.refreshPrayerTimesIfNecessary()
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    /**
     * Gives the screen back at prayer time so the adhan screen is not hidden behind the
     * screensaver. Without the wake lock, the TV may go to sleep when the dream ends.
     */
    private fun endForPrayer() {
        lifecycleScope.launch {
            if (dataStore.tvMode.first()) wakeAndFinish()
        }
    }

    private fun wakeAndFinish() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION") // No replacement works from a Service
        powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "Mawaqeeti:ScreensaverPrayerTime"
        ).acquire(WAKE_MS)
        finish()
    }

    private companion object {
        const val REFRESH_INTERVAL_MS = 10 * 60 * 1000L
        const val WAKE_MS = 30 * 1000L
    }
}
