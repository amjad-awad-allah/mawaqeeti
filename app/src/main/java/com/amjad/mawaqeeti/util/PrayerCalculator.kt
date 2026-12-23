package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import java.time.LocalTime
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale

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
     * The earliest upcoming one wins, not the first in the list: an offset can move
     * Isha past midnight, so "00:05" is still ahead at 23:00.
     *
     * Uses [PrayerTime.key] (stable English identifier) — never a localized name.
     */
    fun findNextPrayer(
        prayers: List<PrayerTime>,
        nextDayFajr: String?,
        now: LocalTime = LocalTime.now()
    ): Pair<PrayerTime, Boolean> {
        fun parse(prayer: PrayerTime) = LocalTime.parse(prayer.time, formatter)

        prayers.filter { now.isBefore(parse(it)) }.minByOrNull(::parse)?.let { return it to false }

        // Nothing is left before midnight → the earliest prayer of tomorrow
        val fajr = PrayerTime(
            key  = "Fajr",
            time = nextDayFajr ?: prayers.find { it.key == "Fajr" }?.time ?: "04:30"
        )
        val tomorrow = prayers.filter { it.key != "Fajr" }.map { it.copy(isPrayed = false) } + fajr
        return tomorrow.minByOrNull(::parse)!! to true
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
    fun findActivePrayer(prayers: List<PrayerTime>, now: LocalTime = LocalTime.now()): PrayerTime? {
        prayers.forEachIndexed { index, prayer ->
            val prayerTime = LocalTime.parse(prayer.time, formatter)
            val nextPrayerTime = prayers.getOrNull(index + 1)
                ?.let { LocalTime.parse(it.time, formatter) }

            val hasStarted = !now.isBefore(prayerTime) // now >= prayerTime
            // A next prayer with an earlier clock time is after midnight, so still ahead
            val hasNotEnded = nextPrayerTime == null || now.isBefore(nextPrayerTime) ||
                nextPrayerTime.isBefore(prayerTime)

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

        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun getProgress(prayerStates: Map<*, *>): Int {
        return prayerStates.values.count { it as Boolean }
    }

    fun getProgressPercentage(prayerStates: Map<String, Boolean>): Float {
        return getProgress(prayerStates) / 5f
    }
}
