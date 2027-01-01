package com.amjad.mawaqeeti.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.ui.adhan.AdhanActivity
import com.amjad.mawaqeeti.util.DeviceUtils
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
    @Inject lateinit var scheduler: NotificationScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val prayerKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
        val phase = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 0)
        val scheduledTime = intent.getLongExtra(EXTRA_SCHEDULED_TIME, 0L)
        // The alarm and WakeGuardService can both report the same adhan. In the far north several
        // prayers can fall in the same minute, and then only one adhan rings
        if (phase == 0) {
            WakeGuardService.done(prayerKey, scheduledTime)
            if (!isFirstAdhanAt(scheduledTime)) return
        }
        val testAdhanAt = intent.getLongExtra(EXTRA_TEST_ADHAN_AT, 0L)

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
                if (testAdhanAt > 0) scheduler.guardTest(prayerKey, testAdhanAt)
                runCatching { PrayerRefreshWorker.enqueueNow(context) }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
                pendingResult.finish()
            }
        }
    }

    private suspend fun alert(context: Context, prayerKey: String, phase: Int, scheduledTime: Long) {
        if (!dataStore.notificationsEnabled.first()) return
        if (isSuspended(context)) return
        if (phase == AlarmPlanner.IQAMA && !iqamaWanted(prayerKey)) return

        val lateMinutes = if (scheduledTime == 0L) 0L else (System.currentTimeMillis() - scheduledTime) / 60_000
        val minutesLeft = (phase - lateMinutes).toInt()
        val tooLate = when (phase) {
            0 -> lateMinutes > MAX_ADHAN_DELAY_MINUTES
            AlarmPlanner.IQAMA -> lateMinutes > MAX_IQAMA_DELAY_MINUTES
            else -> minutesLeft <= 0
        }
        val isFriday = isFridayReminder(prayerKey, phase, LocalDate.now()) && dataStore.fridayReminder.first()
        // The Friday alarm comes on every day, and the one for the guard is never shown. Alarms of
        // older versions of the app can still come too
        if (phase > 0 && phase != AlarmPlanner.REMINDER && !isFriday) return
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
            isFriday = isFriday
        )
        val silent = (alert.isAdhan || alert.isIqama) && alert.sound == AdhanSound.SILENT
        if (DeviceUtils.isPhone(context)) {
            alertOnPhone(context, alert, silent)
            return
        }
        val tvIsOff = !isScreenOn(context)
        // The adhan turns the TV on. The iqama only shows on a TV that is already on
        val showScreen = alert.isAdhan || alert.isIqama && !tvIsOff
        val canOpenScreen = canOpenScreenFromBackground(context)
        // If we may not open the adhan screen ourselves, ask the system to do it
        val fullScreen = showScreen && !canOpenScreen

        if (showScreen) wakeScreen(context)

        // Only the adhan is heard from a TV that is off, because only the adhan turns it on
        if (dataStore.adhanEnabled.first() && !silent && (alert.isAdhan || !tvIsOff)) {
            try {
                AdhanService.start(context, alert, fullScreen, tvWakesUp = tvIsOff)
            } catch (e: Exception) {
                Log.e("Mawaqeeti", "Could not start AdhanService: ${e.message}")
                PrayerNotifications.post(context, alert, fullScreen, withSound = alert.isAdhan)
            }
        } else {
            PrayerNotifications.post(context, alert, fullScreen)
        }

        if (showScreen && canOpenScreen) {
            context.startActivity(AdhanActivity.intent(context, prayerKey, alert.isIqama))
        }
        if (!tvIsOff && phase > 0) ReminderBanner.show(context, alert)
    }

    /**
     * A phone is often in use or in a pocket, so nothing opens over other apps: the notification pops
     * up, and the system opens the adhan screen only if the phone is locked. All alerts are heard with the
     * screen off too, but never while the phone is on silent or vibrate, as in a mosque.
     */
    private suspend fun alertOnPhone(context: Context, alert: PrayerAlert, silent: Boolean) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val mayRing = audio.ringerMode == AudioManager.RINGER_MODE_NORMAL
        if (dataStore.adhanEnabled.first() && !silent && mayRing) {
            try {
                AdhanService.start(context, alert, fullScreen = alert.isAdhan)
                return
            } catch (e: Exception) {
                Log.e("Mawaqeeti", "Could not start AdhanService: ${e.message}")
                PrayerNotifications.post(context, alert, fullScreen = alert.isAdhan, withSound = alert.isAdhan)
                return
            }
        }
        PrayerNotifications.post(context, alert, fullScreen = alert.isAdhan)
    }

    private suspend fun iqamaWanted(prayerKey: String): Boolean =
        dataStore.iqamaReminder.first() && (dataStore.iqamaMinutes.first()[prayerKey] ?: 0) > 0

    /**
     * A TV suspends the apps of the main account while the kids' account is open. Nobody could
     * see or hear the alert then, but it would pause the film there, or the adhan of a copy of
     * this app in that account.
     */
    private fun isSuspended(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && context.packageManager.isPackageSuspended

    private fun isScreenOn(context: Context): Boolean =
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive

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
        private const val EXTRA_TEST_ADHAN_AT = "TEST_ADHAN_AT"
        private const val MAX_ADHAN_DELAY_MINUTES = 10
        private const val MAX_IQAMA_DELAY_MINUTES = 1

        private var lastAdhanAt: Long? = null

        @Synchronized
        private fun isFirstAdhanAt(scheduledTime: Long): Boolean {
            if (scheduledTime == lastAdhanAt) return false
            lastAdhanAt = scheduledTime
            return true
        }

        /** The hour-before reminder for Friday's Dhuhr is the reminder for the Friday prayer. */
        fun isFridayReminder(prayerKey: String, phase: Int, date: LocalDate): Boolean =
            prayerKey == "Dhuhr" && phase == AlarmPlanner.FRIDAY_REMINDER && date.dayOfWeek == DayOfWeek.FRIDAY

        /** @param testAdhanAt only for the reminders of a standby test, see [NotificationScheduler]. */
        fun intent(
            context: Context,
            prayerKey: String,
            minutesBefore: Int,
            scheduledTime: Long,
            testAdhanAt: Long = 0L
        ): Intent =
            Intent(context, AlarmReceiver::class.java)
                .putExtra(EXTRA_TEST_ADHAN_AT, testAdhanAt)
                .putExtra(EXTRA_PRAYER_KEY, prayerKey)
                .putExtra(EXTRA_MINUTES_BEFORE, minutesBefore)
                .putExtra(EXTRA_SCHEDULED_TIME, scheduledTime)
    }
}
