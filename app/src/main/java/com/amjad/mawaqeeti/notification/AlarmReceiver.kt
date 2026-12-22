package com.amjad.mawaqeeti.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.ui.adhan.AdhanActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

/**
 * Runs when a prayer alarm fires: shows and plays the alert, then schedules the next
 * round. The second part runs even if the alert is skipped or fails, because that is
 * what keeps the alarms going day after day.
 */
@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var dataStore: DataStoreManager
    @Inject lateinit var alarms: PrayerAlarmManager

    override fun onReceive(context: Context, intent: Intent) {
        val prayerKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
        val phase = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 0)
        val scheduledTime = intent.getLongExtra(EXTRA_SCHEDULED_TIME, 0L)

        val wakeLock = (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Mawaqeeti:AlarmWakeLock")
            .apply { acquire(30_000L) }
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { alert(context, prayerKey, phase, scheduledTime) }
                    .onFailure { Log.e("Mawaqeeti", "Alert failed for $prayerKey/$phase", it) }
                runCatching { alarms.rescheduleFromCache() }
                    .onFailure { Log.e("Mawaqeeti", "Rescheduling failed", it) }
                runCatching { PrayerRefreshWorker.enqueueNow(context) }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
                pendingResult.finish()
            }
        }
    }

    private suspend fun alert(context: Context, prayerKey: String, phase: Int, scheduledTime: Long) {
        if (!dataStore.notificationsEnabled.first()) return

        val lateMinutes = if (scheduledTime == 0L) 0L else (System.currentTimeMillis() - scheduledTime) / 60_000
        val minutesLeft = (phase - lateMinutes).toInt()
        val tooLate = if (phase == 0) lateMinutes > MAX_ADHAN_DELAY_MINUTES else minutesLeft <= 0
        if (tooLate) {
            Log.w("Mawaqeeti", "Skipped $prayerKey/$phase, $lateMinutes min late")
            return
        }

        val alert = PrayerAlert(
            prayerKey = prayerKey,
            phase = phase,
            minutesLeft = minutesLeft.coerceAtLeast(0),
            langCode = dataStore.languageCode.first(),
            sound = dataStore.adhanSounds.first()[prayerKey] ?: AdhanSound.FULL,
            isFriday = isFridayReminder(prayerKey, phase, LocalDate.now()) && dataStore.fridayReminder.first()
        )
        val silent = alert.isAdhan && alert.sound == AdhanSound.SILENT
        val showScreen = alert.isAdhan && dataStore.tvMode.first()
        val canOpenScreen = canOpenScreenFromBackground(context)
        // If we may not open the adhan screen ourselves, ask the system to do it
        val fullScreen = showScreen && !canOpenScreen

        if (showScreen) wakeScreen(context)

        if (dataStore.adhanEnabled.first() && !silent) {
            try {
                AdhanService.start(context, alert, fullScreen)
            } catch (e: Exception) {
                Log.e("Mawaqeeti", "Could not start AdhanService: ${e.message}")
                PrayerNotifications.post(context, alert, fullScreen, withSound = alert.isAdhan)
            }
        } else {
            PrayerNotifications.post(context, alert, fullScreen)
        }

        if (showScreen && canOpenScreen) {
            context.startActivity(AdhanActivity.intent(context, prayerKey))
        }
    }

    /** Android 10+ only lets an app open a screen from the background with this permission. */
    private fun canOpenScreenFromBackground(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

    /**
     * Turns the TV screen on. AdhanActivity also asks for this, but older TVs and TVs
     * without the overlay permission need it here. Android 14+ may ignore it unless
     * TURN_SCREEN_ON is allowed (run-on-tv.bat does that).
     */
    private fun wakeScreen(context: Context) {
        runCatching {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "Mawaqeeti:AdhanScreen"
                )
                .acquire(10_000L) // released by its timeout
        }.onFailure { Log.w("Mawaqeeti", "Could not wake the screen: ${it.message}") }
    }

    companion object {
        private const val EXTRA_PRAYER_KEY = "PRAYER_KEY"
        private const val EXTRA_MINUTES_BEFORE = "MINUTES_BEFORE"
        private const val EXTRA_SCHEDULED_TIME = "SCHEDULED_TIME"
        private const val MAX_ADHAN_DELAY_MINUTES = 10
        private const val FRIDAY_PHASE = 60

        /** The hour-before reminder for Friday's Dhuhr is the reminder for the Friday prayer. */
        fun isFridayReminder(prayerKey: String, phase: Int, date: LocalDate): Boolean =
            prayerKey == "Dhuhr" && phase == FRIDAY_PHASE && date.dayOfWeek == DayOfWeek.FRIDAY

        fun intent(context: Context, prayerKey: String, minutesBefore: Int, scheduledTime: Long): Intent =
            Intent(context, AlarmReceiver::class.java)
                .putExtra(EXTRA_PRAYER_KEY, prayerKey)
                .putExtra(EXTRA_MINUTES_BEFORE, minutesBefore)
                .putExtra(EXTRA_SCHEDULED_TIME, scheduledTime)
    }
}
