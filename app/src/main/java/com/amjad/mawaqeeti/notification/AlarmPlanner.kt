package com.amjad.mawaqeeti.notification

import com.amjad.mawaqeeti.data.model.PrayerTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class PlannedAlarm(
    val prayerKey: String,
    val minutesBefore: Int,
    val at: LocalDateTime
)

/**
 * Works out when every alarm should ring next. Pure logic, no Android calls.
 *
 * Every prayer + phase, and every iqama, always gets exactly one upcoming alarm.
 */
object AlarmPlanner {

    /** Minutes from the only reminder to the prayer. */
    const val REMINDER = 15

    /**
     * Minutes from the alarm that only calls [WakeGuardService] to the prayer. Nobody sees or hears
     * it. A TV in standby wakes a few times just before the reminder, but not after it, so this
     * alarm has to be due some minutes earlier than [REMINDER].
     */
    const val GUARD = 20

    /** Minutes from the reminder of the Friday prayer to Dhuhr. Planned every day, shown on Fridays. */
    const val FRIDAY_REMINDER = 60

    /** Stands for the iqama in [PlannedAlarm.minutesBefore]. It comes after the adhan, not before. */
    const val IQAMA = -1

    private val formatter = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * @param tomorrowFajr tomorrow's Fajr (HH:mm, offset already applied) when known.
     * @param iqamaMinutes from the adhan to the iqama, by prayer key. 0 means no iqama alarm.
     */
    fun plan(
        prayers: List<PrayerTime>,
        now: LocalDateTime,
        tomorrowFajr: String? = null,
        iqamaMinutes: Map<String, Int> = emptyMap()
    ): List<PlannedAlarm> = prayers.flatMap { prayer ->
        val everyDay = listOf(GUARD, REMINDER, 0)
        val phases = if (prayer.key == "Dhuhr") listOf(FRIDAY_REMINDER) + everyDay else everyDay
        val alarms = phases.map { phase ->
            PlannedAlarm(prayer.key, phase, nextOccurrence(prayer, phase, now, tomorrowFajr))
        }
        val iqama = iqamaMinutes[prayer.key]?.takeIf { it > 0 }?.let { minutes ->
            PlannedAlarm(prayer.key, IQAMA, nextOccurrence(prayer, -minutes, now, tomorrowFajr))
        }
        alarms + listOfNotNull(iqama)
    }

    private fun nextOccurrence(
        prayer: PrayerTime,
        minutesBefore: Int,
        now: LocalDateTime,
        tomorrowFajr: String?
    ): LocalDateTime {
        val today = now.toLocalDate()
        // Day +2 is needed when a reminder falls on the evening before the prayer
        // (Fajr at 00:10 has its reminder at 23:55), and yesterday when the iqama
        // falls after midnight.
        return (-1L..2L)
            .map { today.plusDays(it) }
            .map { date -> prayerDateTime(prayer, date, today, tomorrowFajr).minusMinutes(minutesBefore.toLong()) }
            .first { it.isAfter(now) }
    }

    private fun prayerDateTime(
        prayer: PrayerTime,
        date: LocalDate,
        today: LocalDate,
        tomorrowFajr: String?
    ): LocalDateTime {
        val time = if (prayer.key == "Fajr" && date == today.plusDays(1) && tomorrowFajr != null) {
            tomorrowFajr
        } else {
            prayer.time
        }
        return date.atTime(LocalTime.parse(time, formatter))
    }
}
