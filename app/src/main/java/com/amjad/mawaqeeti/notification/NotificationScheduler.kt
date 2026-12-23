package com.amjad.mawaqeeti.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.amjad.mawaqeeti.ui.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands planned alarms to [AlarmManager].
 *
 * The adhan uses [AlarmManager.setAlarmClock], which the system never delays, even in
 * Doze. Reminders use setExactAndAllowWhileIdle. Setting an alarm again replaces the
 * previous one for the same prayer + phase, so this is safe to call at any time.
 */
@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(alarms: List<PlannedAlarm>) {
        alarms.forEach { alarm ->
            val triggerAt = alarm.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            scheduleAt(
                alarm.prayerKey,
                alarm.minutesBefore,
                triggerAt,
                requestCode(alarm.prayerKey, alarm.minutesBefore)
            )
        }
    }

    /** Used by the test lab. Goes through exactly the same path as a real alarm. */
    fun scheduleTest(prayerKey: String, minutesBefore: Int, delaySeconds: Int) {
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        // Separate request code, so a test never replaces a real alarm
        scheduleAt(prayerKey, minutesBefore, triggerAt, "test_$prayerKey".hashCode() + minutesBefore)
    }

    private fun scheduleAt(prayerKey: String, minutesBefore: Int, triggerAt: Long, requestCode: Int) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            AlarmReceiver.intent(context, prayerKey, minutesBefore, triggerAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (minutesBefore == 0) {
                val showApp = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showApp), pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            // Android 12/12L only: the user switched the exact alarm permission off
            Log.w("Mawaqeeti", "Exact alarm permission denied, using inexact fallback: ${e.message}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    /** Stable per prayer + phase. Depends on the English key, never on a localized name. */
    private fun requestCode(prayerKey: String, minutesBefore: Int): Int =
        (prayerKey.hashCode() * 31 + minutesBefore).let { if (it < 0) -it else it }
}
