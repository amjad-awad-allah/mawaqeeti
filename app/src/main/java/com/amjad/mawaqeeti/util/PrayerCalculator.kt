package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.StoredTimes
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class NextPrayer(val key: String, val at: LocalDateTime)

object PrayerCalculator {

    private val formatter = DateTimeFormatter.ofPattern("HH:mm")

    fun applyOffsets(time: String, offsetMinutes: Int): String {
        if (offsetMinutes == 0) return time
        return LocalTime.parse(time, formatter).plusMinutes(offsetMinutes.toLong()).format(formatter)
    }

    /**
     * The next prayer after [now], or null if no times are stored.
     *
     * The earliest one ahead wins, not the first in the list: an offset can move Isha past
     * midnight, so "00:05" is still ahead at 23:00.
     */
    fun nextPrayer(stored: StoredTimes, now: LocalDateTime): NextPrayer? {
        val today = now.toLocalDate()
        val times = stored.on(today) ?: return null
        val tomorrow = times.prayers.map {
            if (it.key == "Fajr" && times.tomorrowFajr != null) it.copy(time = times.tomorrowFajr) else it
        }
        return listOf(today to times.prayers, today.plusDays(1) to tomorrow)
            .flatMap { (day, prayers) ->
                prayers.map { NextPrayer(it.key, day.atTime(LocalTime.parse(it.time, formatter))) }
            }
            .filter { it.at.isAfter(now) }
            .minByOrNull { it.at }
    }

    /** [prayers] with the time that the countdown to [next] runs to. After Isha that is tomorrow's Fajr. */
    fun withNext(prayers: List<PrayerTime>, next: NextPrayer?): List<PrayerTime> =
        prayers.map { if (it.key == next?.key) it.copy(time = next.at.format(formatter)) else it }

    /** From [now] to [target], HH:mm:ss. */
    fun countdown(now: LocalDateTime, target: LocalDateTime): String {
        val total = Duration.between(now, target).seconds.coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, total / 60 % 60, total % 60)
    }
}
