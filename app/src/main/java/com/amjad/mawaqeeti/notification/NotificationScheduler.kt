package com.amjad.mawaqeeti.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.amjad.mawaqeeti.ui.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands planned alarms to [AlarmManager].
 *
 * The adhan and the reminder before it use [AlarmManager.setAlarmClock], which the system never
 * delays, even in Doze. The reminder does so for [WakeGuardService]: a TV in standby wakes on its
 * own shortly before an alarm clock, so it wakes before the reminder and once more before the adhan.
 * The others use setExactAndAllowWhileIdle. Setting an alarm again replaces the previous one for
 * the same prayer + phase, so this is safe to call at any time.
 */
@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** @param guardLanguage set on TVs, where [WakeGuardService] always runs and looks after an adhan that is close. */
    fun schedule(alarms: List<PlannedAlarm>, guardLanguage: String? = null) {
        WakeGuardService.keepRunning(context, guardLanguage)
        alarms.forEach { alarm ->
            val triggerAt = alarm.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val requestCode = requestCode(alarm.prayerKey, alarm.minutesBefore)
            scheduleAt(alarm.prayerKey, alarm.minutesBefore, triggerAt, requestCode)
            if (alarm.minutesBefore == 0) guard(alarm.prayerKey, triggerAt, requestCode, guardLanguage)
        }
    }

    private fun guard(prayerKey: String, at: Long, requestCode: Int, language: String?) {
        WakeGuardService.drop(requestCode, newTime = at)
        if (language != null && WakeGuardService.isClose(at)) {
            WakeGuardService.guard(context, GuardedAlarm(prayerKey, at, requestCode, language))
        }
    }

    /** Rings a guarded adhan now, in place of its alarm. */
    fun ringNow(alarm: GuardedAlarm) {
        val intent = AlarmReceiver.intent(context, alarm.prayerKey, 0, alarm.at)
        // The system still holds the alarm and would deliver it as soon as the TV is on
        alarmManager.cancel(
            PendingIntent.getBroadcast(
                context, alarm.requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        context.sendBroadcast(intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND))
    }

    /** Used by the test lab. Goes through exactly the same path as a real alarm. */
    fun scheduleTest(prayerKey: String, minutesBefore: Int, delaySeconds: Int) {
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        scheduleAt(prayerKey, minutesBefore, triggerAt, testCode(prayerKey, minutesBefore))
        if (minutesBefore == 0) guardTest(prayerKey, triggerAt)
    }

    /**
     * An adhan far enough away for the TV to fall fast asleep, with the two alarms that lead up
     * to it, because they are what calls [WakeGuardService].
     */
    fun scheduleStandbyTest(prayerKey: String, delayMinutes: Int) {
        val adhanAt = System.currentTimeMillis() + delayMinutes * 60_000L
        listOf(AlarmPlanner.GUARD, AlarmPlanner.REMINDER, 0).forEach { phase ->
            scheduleAt(prayerKey, phase, adhanAt - phase * 60_000L, testCode(prayerKey, phase), testAdhanAt = adhanAt)
        }
    }

    /** A real adhan is guarded by [schedule], which every alarm calls. A test is not in that plan. */
    fun guardTest(prayerKey: String, adhanAt: Long) =
        guard(prayerKey, adhanAt, testCode(prayerKey, 0), Locale.getDefault().language)

    /** Separate from the real ones, so a test never replaces a real alarm. */
    private fun testCode(prayerKey: String, minutesBefore: Int) = "test_$prayerKey".hashCode() + minutesBefore

    private fun scheduleAt(
        prayerKey: String,
        minutesBefore: Int,
        triggerAt: Long,
        requestCode: Int,
        testAdhanAt: Long = 0L
    ) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            AlarmReceiver.intent(context, prayerKey, minutesBefore, triggerAt, testAdhanAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (minutesBefore == 0 || minutesBefore == AlarmPlanner.REMINDER) {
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
