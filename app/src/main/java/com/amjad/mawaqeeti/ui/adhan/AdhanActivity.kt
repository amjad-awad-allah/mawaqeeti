package com.amjad.mawaqeeti.ui.adhan

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.notification.AdhanService
import com.amjad.mawaqeeti.ui.home.PhoneAdhanScreen
import com.amjad.mawaqeeti.ui.home.TvAdhanScreen
import com.amjad.mawaqeeti.ui.home.TvIqamaScreen
import com.amjad.mawaqeeti.ui.theme.ThemeMawaqeeti
import com.amjad.mawaqeeti.util.DeviceUtils
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.LocaleUtils
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * The full-screen adhan, and the iqama after it. Turns the screen on and keeps it on while it is showing.
 * It plays no sound itself: [AdhanService] does. Closing it stops the sound.
 */
class AdhanActivity : ComponentActivity() {

    private var prayerKey by mutableStateOf("")
    private var isIqama by mutableStateOf(false)
    private var alertCount by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleUtils.applyChosenLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // In case the window took its direction from the device's language, not the app's
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        turnScreenOn()
        readIntent()

        val dataStore = DataStoreManager(this)
        val isPhone = DeviceUtils.isPhone(this)
        setContent {
            val background by dataStore.lavaPerformanceMode.collectAsState(initial = "BATTERY_SAVER")
            val times by dataStore.storedTimes.collectAsState(initial = null)
            val iqamaMinutes by dataStore.iqamaMinutes.collectAsState(initial = emptyMap())
            var now by remember { mutableStateOf(LocalDateTime.now()) }
            LaunchedEffect(Unit) {
                while (true) {
                    now = LocalDateTime.now()
                    delay(1000)
                }
            }
            val prayers = times?.on(now.toLocalDate())?.prayers.orEmpty().filter { it.key == prayerKey }
            val iqama = Iqama.countdown(prayers, iqamaMinutes, now.toLocalTime())

            ThemeMawaqeeti {
                // A new alert restarts the auto-close timer
                key(alertCount) {
                    if (isPhone) {
                        PhoneAdhanScreen(prayerKey, isIqama, background, iqama?.secondsLeft, onClose = ::close)
                    } else if (isIqama) {
                        TvIqamaScreen(prayerKey, background, onClose = ::close)
                    } else {
                        TvAdhanScreen(prayerKey, background, iqama?.secondsLeft, onClose = ::close)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent()
        alertCount++
    }

    private fun readIntent() {
        prayerKey = intent.getStringExtra(EXTRA_PRAYER_KEY).orEmpty()
        isIqama = intent.getBooleanExtra(EXTRA_IQAMA, false)
    }

    /** The Home button: the user wants the adhan gone. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        close()
    }

    override fun onDestroy() {
        // Covers the Back button
        if (isFinishing) AdhanService.stop(this)
        super.onDestroy()
    }

    private fun close() {
        AdhanService.stop(this)
        finish()
    }

    @Suppress("DEPRECATION")
    private fun turnScreenOn() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        private const val EXTRA_PRAYER_KEY = "PRAYER_KEY"
        private const val EXTRA_IQAMA = "IQAMA"

        fun intent(context: Context, prayerKey: String, isIqama: Boolean = false): Intent =
            Intent(context, AdhanActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_PRAYER_KEY, prayerKey)
                .putExtra(EXTRA_IQAMA, isIqama)
    }
}
