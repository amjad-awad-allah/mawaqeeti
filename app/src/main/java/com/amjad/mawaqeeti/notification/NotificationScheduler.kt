package com.amjad.mawaqeeti.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.amjad.mawaqeeti.data.model.PrayerTime
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules and cancels per-prayer alarms using [AlarmManager.setExactAndAllowWhileIdle]
 * to ensure alarms fire reliably even when the device is in Doze mode.
 *
 * All prayer identification uses the stable English [PrayerTime.key] — never
 * a localized Arabic name. This ensures [generateRequestCode] is consistent
 * across scheduling and cancellation regardless of the app's language setting.
 */
@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * Schedules multi-phase alarms for each prayer that has not yet been prayed.
     * Called only on device boot or explicit refresh (NOT on every DataStore change).
     */
    fun scheduleAlarmsForPrayers(prayers: List<PrayerTime>) {
        prayers.forEach { prayer ->
            if (!prayer.isPrayed) {
                scheduleMultiPhaseAlarms(prayer)
            }
        }
    }

    private fun scheduleMultiPhaseAlarms(prayer: PrayerTime) {
        val prayerTime = LocalTime.parse(prayer.time, DateTimeFormatter.ofPattern("HH:mm"))

        // Alert phases in minutes before the prayer time
        val phases = listOf(60, 30, 15, 5, 0)

        phases.forEach { minutesBefore ->
            val nowTime    = LocalTime.now()
            val targetTime = prayerTime.minusMinutes(minutesBefore.toLong())

            // Schedule today if time hasn't passed; otherwise schedule for tomorrow
            val scheduleDateTime = if (targetTime.isAfter(nowTime)) {
                LocalDateTime.now().with(targetTime)
            } else {
                LocalDateTime.now().plusDays(1).with(targetTime)
            }

            scheduleAlarm(prayer.key, scheduleDateTime, minutesBefore)
        }
    }

    private fun scheduleAlarm(prayerKey: String, dateTime: LocalDateTime, minutesBefore: Int) {
        val triggerAt = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            // Use English key as the primary identifier — AlarmReceiver reads PRAYER_KEY
            putExtra("PRAYER_KEY", prayerKey)
            putExtra("MINUTES_BEFORE", minutesBefore)
            putExtra("SCHEDULED_TIME", triggerAt)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            generateRequestCode(prayerKey, minutesBefore),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            // setExactAndAllowWhileIdle is required for Doze mode compatibility.
            // This is the correct API for prayer-time alarms which must fire on time.
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        } catch (e: SecurityException) {
            // Fallback for devices where exact alarm permission was not granted
            android.util.Log.w("Mawaqeeti", "Exact alarm permission denied, using inexact fallback: ${e.message}")
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
    }

    /**
     * Cancels all scheduled alarm phases for a given prayer.
     * Uses the stable English [prayerKey] to match codes set in [scheduleAlarm].
     */
    fun cancelAlarmsForPrayer(prayerKey: String) {
        listOf(60, 30, 15, 5, 0).forEach { minutesBefore ->
            val intent = Intent(context, AlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                generateRequestCode(prayerKey, minutesBefore),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            pendingIntent?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }

    /**
     * Generates a unique, deterministic request code for a prayer+phase combination.
     * Stability depends on using the English [prayerKey] — never a localized name.
     */
    private fun generateRequestCode(prayerKey: String, minutesBefore: Int): Int {
        return (prayerKey.hashCode() * 31 + minutesBefore).let { if (it < 0) -it else it }
    }
}
