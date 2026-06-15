package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import java.time.LocalTime
import java.time.Duration
import java.time.format.DateTimeFormatter

object PrayerCalculator {
    private val formatter = DateTimeFormatter.ofPattern("HH:mm")

    fun applyOffsets(time: String, offsetMinutes: Int): String {
        if (offsetMinutes == 0) return time
        val prayerTime = LocalTime.parse(time, formatter)
        return prayerTime.plusMinutes(offsetMinutes.toLong()).format(formatter)
    }

    /**
     * Finds the next upcoming prayer relative to the current time.
     *
     * Returns a [Pair] of the next [PrayerTime] and a flag indicating
     * whether the prayer is on the next calendar day.
     *
     * Uses [PrayerTime.key] (stable English identifier) — never a localized name.
     */
    fun findNextPrayer(prayers: List<PrayerTime>, nextDayFajr: String?): Pair<PrayerTime, Boolean> {
        val now = LocalTime.now()

        for (prayer in prayers) {
            val prayerTime = LocalTime.parse(prayer.time, formatter)
            if (now.isBefore(prayerTime)) {
                return prayer to false
            }
        }

        // All prayers for today have passed → return tomorrow's Fajr
        val tomorrowFajr = PrayerTime(
            key      = "Fajr",
            time     = nextDayFajr ?: "04:30",
            isPrayed = false
        )
        return tomorrowFajr to true
    }

    /**
     * Finds the currently "active" prayer — i.e. the latest prayer whose
     * start time has been reached AND whose time window has NOT yet ended.
     *
     * A prayer's time window ends when the NEXT prayer begins.
     * This prevents a prayer from staying "active" indefinitely past its window.
     *
     * Uses [PrayerTime.key] for identification — never localized names.
     */
    fun findActivePrayer(prayers: List<PrayerTime>): PrayerTime? {
        val now = LocalTime.now()

        prayers.forEachIndexed { index, prayer ->
            val prayerTime = LocalTime.parse(prayer.time, formatter)
            val nextPrayerTime = prayers.getOrNull(index + 1)
                ?.let { LocalTime.parse(it.time, formatter) }

            val hasStarted = !now.isBefore(prayerTime) // now >= prayerTime
            val hasNotEnded = nextPrayerTime == null || now.isBefore(nextPrayerTime)

            if (hasStarted && hasNotEnded) {
                return prayer
            }
        }
        return null
    }

    fun calculateTimeRemaining(prayerTime: String, isNextDay: Boolean): String {
        val now = LocalTime.now()
        val target = LocalTime.parse(prayerTime, formatter)

        val duration = if (isNextDay) {
            val untilMidnight = Duration.between(now, LocalTime.MAX).plusSeconds(1)
            val fromMidnight = Duration.between(LocalTime.MIN, target)
            untilMidnight.plus(fromMidnight)
        } else {
            Duration.between(now, target)
        }

        val hours = duration.toHours()
        val minutes = duration.toMinutes() % 60
        val seconds = duration.seconds % 60

        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun getProgress(prayerStates: Map<*, *>): Int {
        return prayerStates.values.count { it as Boolean }
    }

    fun getProgressPercentage(prayerStates: Map<String, Boolean>): Float {
        return getProgress(prayerStates) / 5f
    }
}
