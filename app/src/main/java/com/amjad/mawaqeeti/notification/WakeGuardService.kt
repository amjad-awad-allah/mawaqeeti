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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** An adhan that is close. [requestCode] is the one of its alarm. */
data class GuardedAlarm(val prayerKey: String, val at: Long, val requestCode: Int, val langCode: String)

/**
 * Keeps the app alive on a TV, stays awake for the last minutes before the adhan and rings it
 * on time.
 *
 * Some TVs (seen on a TCL with Android 12) close the apps in the background as soon as they go
 * to standby, and then refuse to start them again, even for their own alarms, unless
 * [AppPermission.AUTO_START][com.amjad.mawaqeeti.util.AppPermission.AUTO_START] is allowed. They
 * spare an app with a foreground service, so on a TV this service always runs. See [keepRunning].
 *
 * The same TV quietly turns the wake-up alarms of all apps into alarms that do not wake it. With
 * the screen off, such an alarm is held back until something else happens. The TV still wakes for
 * a moment on its own in the last 15 minutes before an alarm clock, and then hands over what is
 * due. The reminder and the adhan are both alarm clocks, so there are two chances: before the
 * reminder the TV hands over the alarm of [AlarmPlanner.GUARD], and before the adhan the reminder.
 * Each of them calls [guard], and from then on the adhan does not depend on the alarm any more.
 *
 * Such a TV can also stop every app soon after it woke, which [WAKE_LOCK_TAG] prevents. If it
 * still falls asleep, Android usually wakes it again in the last 2 minutes before the adhan's
 * alarm clock. So that must stay set, and [watch] looks at the clock every second, because
 * [delay] does not count the time the TV was asleep.
 *
 * On other TVs the alarm is on time, and [AlarmReceiver] calls [done].
 */
@AndroidEntryPoint
class WakeGuardService : Service() {

    @Inject lateinit var alarms: PrayerAlarmManager
    @Inject lateinit var scheduler: NotificationScheduler

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wakeLock: PowerManager.WakeLock? = null
    private var awakeUntil = 0L
    private var watching = false
    private var lastStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        if (!showForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        if (intent == null) {
            // The app was closed and the system started this service again, so nothing is planned yet
            scope.launch {
                runCatching { alarms.rescheduleFromCache() }
                    .onFailure { Log.e("Mawaqeeti", "Rescheduling failed", it) }
                startWatching()
            }
        } else {
            startWatching()
            changes.trySend(Unit) // this start may not be wanted any more
        }
        return START_STICKY
    }

    @Synchronized
    private fun startWatching() {
        if (watching) return
        watching = true
        scope.launch { watch() }
    }

    private suspend fun watch() {
        while (true) {
            val next = prepare()
            if (next == null) {
                changes.receive()
                continue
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

    /**
     * Brings the wake lock and the notification up to date, and ends the service if nobody needs it.
     * On the main thread, like [onStartCommand] and [onDestroy].
     *
     * @return the next adhan to look after, if one is close.
     */
    private suspend fun prepare(): GuardedAlarm? = withContext(Dispatchers.Main) {
        val next = guarded.values.minByOrNull { it.at }
        stayAwakeUntil(guarded.values.maxOfOrNull { it.at } ?: 0L)
        if (next != null || !stopIfUnused()) showForeground()
        next
    }

    private fun stopIfUnused(): Boolean = synchronized(guarded) {
        if (language != null || guarded.isNotEmpty()) return false
        running = false
        // Does nothing if another start is already on its way
        stopSelfResult(lastStartId)
    }

    private fun stayAwakeUntil(time: Long) {
        if (time == awakeUntil) return
        awakeUntil = time
        wakeLock?.takeIf { it.isHeld }?.release()
        if (time == 0L) return
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            .apply {
                setReferenceCounted(false)
                acquire((time - System.currentTimeMillis()).coerceAtLeast(0) + 60_000L)
            }
    }

    private var shown: Pair<GuardedAlarm?, String>? = null

    /** @return false if Android does not allow it, which can happen when it starts the service again. */
    private fun showForeground(): Boolean {
        val alarm = guarded.values.minByOrNull { it.at }
        val content = alarm to (alarm?.langCode ?: language ?: Locale.getDefault().language)
        if (content == shown) return true
        return runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification(content.first, content.second),
                // The type for alarm apps. It only exists since Android 14
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
                } else 0
            )
            shown = content
        }.onFailure { Log.w("Mawaqeeti", "The guard may not run: ${it.message}") }.isSuccess
    }

    private fun notification(alarm: GuardedAlarm?, langCode: String): Notification {
        val strings = LocaleUtils.applyLanguage(this, langCode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(
                NotificationChannel(
                    CHANNEL, strings.getString(R.string.channel_guard), NotificationManager.IMPORTANCE_MIN
                )
            )
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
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
        running = false
        scope.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        /** A minute more than [AlarmPlanner.GUARD], in case that alarm comes a moment early. */
        const val WINDOW_MS = (AlarmPlanner.GUARD + 1) * 60_000L

        private const val NOTIFICATION_ID = 1002
        private const val CHANNEL = "adhan_guard"

        /** In standby, a TCL lets go of all wake locks after 10 to 180 seconds, but not of one with this word. */
        private const val WAKE_LOCK_TAG = "Mawaqeeti:WakeGuard:TCL-WAKELOCK"
        private const val ALARM_HEAD_START_MS = 1_000L
        private const val MAX_STEP_MS = 1_000L
        private const val RINGING_MS = 10_000L

        private val guarded = ConcurrentHashMap<Int, GuardedAlarm>()

        /** Tells [watch] to look at [guarded] and [language] again. */
        private val changes = Channel<Unit>(Channel.CONFLATED)

        /** Set while the service should also run between two prayers. */
        @Volatile private var language: String? = null
        @Volatile private var running = false

        /** For the test lab. */
        val isRunning: Boolean get() = running

        /** @param langCode for the notification, or null if the alerts are off, so that nothing needs a guard. */
        fun keepRunning(context: Context, langCode: String?) {
            if (langCode != null && langCode == language && running) return
            synchronized(guarded) {
                language = langCode
                if (langCode == null) guarded.clear()
            }
            if (langCode == null) changes.trySend(Unit) else wakeUp(context)
        }

        fun isClose(at: Long, now: Long = System.currentTimeMillis()): Boolean = at - now in 1..WINDOW_MS

        fun guard(context: Context, alarm: GuardedAlarm) {
            if (guarded[alarm.requestCode] == alarm && running) return
            synchronized(guarded) { guarded[alarm.requestCode] = alarm }
            if (!wakeUp(context)) guarded.remove(alarm.requestCode, alarm)
        }

        /** The alarm was on time after all, so there is nothing left to ring. */
        fun done(prayerKey: String, at: Long) {
            guarded.values.removeAll { it.prayerKey == prayerKey && it.at == at }
        }

        /** Forgets this alarm if it was moved to another time before it was due. */
        fun drop(requestCode: Int, newTime: Long, now: Long = System.currentTimeMillis()) {
            guarded.computeIfPresent(requestCode) { _, old -> if (old.at != newTime && now < old.at) null else old }
        }

        /** A running service is only told to look again, because Android can refuse a start from the background. */
        private fun wakeUp(context: Context): Boolean {
            changes.trySend(Unit)
            if (synchronized(guarded) { running }) return true
            return try {
                ContextCompat.startForegroundService(context, Intent(context, WakeGuardService::class.java))
                true
            } catch (e: Exception) {
                // Not allowed right now. The normal alarms are still set
                Log.w("Mawaqeeti", "The guard could not start: ${e.message}")
                false
            }
        }
    }
}
