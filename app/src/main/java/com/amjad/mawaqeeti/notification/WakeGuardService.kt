package com.amjad.mawaqeeti.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.util.LocaleUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** An adhan that is close. [requestCode] is the one of its alarm. */
data class GuardedAlarm(val prayerKey: String, val at: Long, val requestCode: Int, val langCode: String)

/**
 * Stays awake for the last minutes before the adhan and rings it on time.
 *
 * Some TVs (seen on a TCL with Android 12) quietly turn the wake-up alarms of all apps into
 * alarms that do not wake the TV. With the screen off, such an alarm is held back until
 * something else happens. The TV still wakes for a moment on its own in the last 15 minutes
 * before an alarm clock, and then hands over the reminders that are due. The first of these
 * starts this service, which does not depend on the alarm any more.
 *
 * Such a TV can also stop every app soon after it woke, which [WAKE_LOCK_TAG] prevents. If it
 * still falls asleep, Android usually wakes it again in the last 2 minutes before the alarm
 * clock. So the alarm clock must stay set, and [waitAndRing] looks at the clock every second,
 * because [delay] does not count the time the TV was asleep.
 *
 * On other TVs the alarm is on time, and [AlarmReceiver] calls [done].
 */
@AndroidEntryPoint
class WakeGuardService : Service() {

    @Inject lateinit var alarms: PrayerAlarmManager
    @Inject lateinit var scheduler: NotificationScheduler

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wakeLock: PowerManager.WakeLock? = null
    private var waiting = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarm = intent?.toGuardedAlarm()
        showForeground(alarm)
        if (alarm == null) {
            if (guarded.isEmpty()) stopSelf()
            return START_NOT_STICKY
        }

        guarded[alarm.requestCode] = alarm
        stayAwakeUntil(guarded.values.maxOf { it.at })
        if (flags and START_FLAG_REDELIVERY != 0) {
            // The TV killed the app meanwhile, so check that this adhan is still wanted
            scope.launch { runCatching { alarms.rescheduleFromCache() } }
        }
        if (!waiting) {
            waiting = true
            scope.launch { waitAndRing() }
        }
        return START_REDELIVER_INTENT
    }

    private suspend fun waitAndRing() {
        while (true) {
            val next = guarded.values.minByOrNull { it.at }
            if (next == null) {
                if (stopIfIdle()) return else continue
            }
            val left = next.at + ALARM_HEAD_START_MS - System.currentTimeMillis()
            if (left > 0) {
                // In short steps, because the list and the clock can change, and the TV can sleep
                delay(left.coerceAtMost(MAX_STEP_MS))
            } else if (guarded.remove(next.requestCode, next)) {
                Log.i("Mawaqeeti", "Guard rings ${next.prayerKey}")
                scheduler.ringNow(next)
                delay(RINGING_MS) // the receiver needs the TV awake until the adhan has started
            }
        }
    }

    /** On the main thread, like [onStartCommand], so that no new adhan slips in between. */
    private suspend fun stopIfIdle(): Boolean = withContext(Dispatchers.Main) {
        guarded.isEmpty().also { if (it) stopSelf() }
    }

    private fun stayAwakeUntil(time: Long) {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            .apply {
                setReferenceCounted(false)
                acquire((time - System.currentTimeMillis()).coerceAtLeast(0) + 60_000L)
            }
    }

    private fun showForeground(alarm: GuardedAlarm?) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(alarm),
            // The type for alarm apps. It only exists since Android 14
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            } else 0
        )
    }

    private fun notification(alarm: GuardedAlarm?): Notification {
        val strings = LocaleUtils.applyLanguage(this, alarm?.langCode ?: "en")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(
                NotificationChannel(
                    CHANNEL, strings.getString(R.string.channel_guard), NotificationManager.IMPORTANCE_MIN
                )
            )
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(
                if (alarm == null) strings.getString(R.string.channel_guard)
                else strings.getString(
                    R.string.guard_waiting, LocaleUtils.getPrayerDisplayName(strings, alarm.prayerKey)
                )
            )
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        guarded.clear()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        /** The TV wakes on its own at most 15 minutes before an alarm clock. */
        const val WINDOW_MS = 20 * 60_000L

        private const val NOTIFICATION_ID = 1002
        private const val CHANNEL = "adhan_guard"

        /** In standby, a TCL lets go of all wake locks after 10 to 180 seconds, but not of one with this word. */
        private const val WAKE_LOCK_TAG = "Mawaqeeti:WakeGuard:TCL-WAKELOCK"
        private const val ALARM_HEAD_START_MS = 1_000L
        private const val MAX_STEP_MS = 1_000L
        private const val RINGING_MS = 10_000L

        private val guarded = ConcurrentHashMap<Int, GuardedAlarm>()

        fun isClose(at: Long, now: Long = System.currentTimeMillis()): Boolean = at - now in 1..WINDOW_MS

        fun start(context: Context, alarm: GuardedAlarm) {
            if (guarded[alarm.requestCode] == alarm) return
            try {
                ContextCompat.startForegroundService(context, alarm.writeTo(Intent(context, WakeGuardService::class.java)))
            } catch (e: Exception) {
                // Not allowed from the background right now. The normal alarm is still set
                Log.w("Mawaqeeti", "No wake guard for ${alarm.prayerKey}: ${e.message}")
            }
        }

        /** The alarm was on time after all, so there is nothing left to ring. */
        fun done(prayerKey: String, at: Long) {
            guarded.values.removeAll { it.prayerKey == prayerKey && it.at == at }
        }

        /** Forgets this alarm if it was moved to another time before it was due. */
        fun drop(requestCode: Int, newTime: Long, now: Long = System.currentTimeMillis()) {
            guarded.computeIfPresent(requestCode) { _, old -> if (old.at != newTime && now < old.at) null else old }
        }

        private fun GuardedAlarm.writeTo(intent: Intent): Intent = intent
            .putExtra("PRAYER_KEY", prayerKey).putExtra("AT", at)
            .putExtra("REQUEST_CODE", requestCode).putExtra("LANG", langCode)

        private fun Intent.toGuardedAlarm(): GuardedAlarm? = getStringExtra("PRAYER_KEY")?.let {
            GuardedAlarm(it, getLongExtra("AT", 0L), getIntExtra("REQUEST_CODE", 0), getStringExtra("LANG") ?: "en")
        }
    }
}
