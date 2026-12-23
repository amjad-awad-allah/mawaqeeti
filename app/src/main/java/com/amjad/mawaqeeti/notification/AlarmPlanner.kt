package com.amjad.mawaqeeti.notification

import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings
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
 * Every prayer + phase, and every iqama, always gets exactly one upcoming alarm. A prayer that is
 * already marked as prayed only skips today: its next alarm is tomorrow's.
 */
object AlarmPlanner {

    /** Alert phases in minutes before the prayer. 0 is the adhan itself. */
    val PHASES = listOf(60, 30, 15, 5, 0)

    /** Stands for the iqama in [PlannedAlarm.minutesBefore]. It comes after the adhan, not before. */
    const val IQAMA = -1

    private val formatter = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * The best known times for today. Until today's times are fetched, the stored ones are
     * from an earlier day, and the "next day" Fajr stored with them is the one closest to
     * today's. Yesterday's Fajr can be minutes off, or an hour when the clocks change.
     */
    fun timingsForToday(stored: Timings, nextDayFajr: String?, storedForToday: Boolean): Timings =
        if (storedForToday || nextDayFajr == null) stored else stored.copy(Fajr = nextDayFajr)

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
        val alarms = PHASES.map { phase ->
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
        // (Fajr at 00:30 has its 60-minute reminder at 23:30), and yesterday when the iqama
        // falls after midnight.
        return (-1L..2L)
            .map { today.plusDays(it) }
            .filterNot { it == today && prayer.isPrayed }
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
