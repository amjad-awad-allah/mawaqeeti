package com.amjad.mawaqeeti.data.model

import com.amjad.mawaqeeti.util.PrayerCalculator.applyOffsets
import java.time.LocalDate

/** The times as they were last fetched, and what they were fetched for. */
data class StoredTimes(
    val timings: Timings? = null,
    /** Fajr of the day after [date]. */
    val nextDayFajr: String? = null,
    /** The day the times are for (yyyy-MM-dd). */
    val date: String? = null,
    val city: String? = null,
    /** In epoch milliseconds. */
    val fetchedAt: Long? = null,
    /** The difference between the city and UTC on [date], for example "+02:00". */
    val utcOffset: String? = null,
    /** The place and method they were fetched for, see SavedLocation.timesSource. Null before the first fetch. */
    val source: String? = null,
    /** The user's adjustments in minutes, by prayer key. */
    val offsets: Map<String, Int> = emptyMap(),
    /** The days after [date], in order, for when the internet is gone. */
    val laterDays: List<StoredDay> = emptyList()
) {
    /** The last day whose times are stored. */
    val lastDate: String? get() = laterDays.lastOrNull()?.date ?: date

    /** These times as if they had been fetched [today], or for the last stored day before it. */
    fun asOf(today: LocalDate): StoredTimes {
        // These dates sort like the days
        val index = laterDays.indexOfLast { it.date <= today.toString() }
        if (index < 0) return this
        val day = laterDays[index]
        val following = laterDays.drop(index + 1)
        return copy(
            timings = day.timings, nextDayFajr = following.firstOrNull()?.timings?.Fajr,
            date = day.date, utcOffset = day.utcOffset, laterDays = following
        )
    }

    /**
     * The best known times for [today], or null if there are none.
     *
     * If today is not stored, they are from an earlier day, and a "next day"
     * Fajr stored with them is the one closest to today's. Yesterday's Fajr can be minutes off, or
     * an hour when the clocks change.
     */
    fun on(today: LocalDate): DayTimes? = asOf(today).nearest(today)

    private fun nearest(today: LocalDate): DayTimes? {
        if (timings == null) return null
        fun adjusted(prayer: String, time: String) = PrayerTime(prayer, applyOffsets(time, offsets[prayer] ?: 0))

        val tomorrowFajr = nextDayFajr?.let { adjusted("Fajr", it).time }
        val isForToday = date == today.toString()
        return DayTimes(
            prayers = listOf(
                adjusted("Fajr", if (isForToday) timings.Fajr else nextDayFajr ?: timings.Fajr),
                adjusted("Dhuhr", timings.Dhuhr),
                adjusted("Asr", timings.Asr),
                adjusted("Maghrib", timings.Maghrib),
                adjusted("Isha", timings.Isha)
            ),
            tomorrowFajr = tomorrowFajr.takeIf { isForToday }
        )
    }
}

/** The adjusted times of one day. [tomorrowFajr] is null if it is not known. */
data class DayTimes(val prayers: List<PrayerTime>, val tomorrowFajr: String?)
