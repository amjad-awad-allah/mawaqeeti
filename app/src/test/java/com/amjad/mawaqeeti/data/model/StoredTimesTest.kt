package com.amjad.mawaqeeti.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StoredTimesTest {

    private val day = LocalDate.of(2027, 4, 1)
    private val stored = StoredTimes(
        timings = Timings("05:11", "13:30", "17:00", "20:00", "21:50"),
        nextDayFajr = "05:09",
        date = "2027-04-01"
    )

    private fun DayTimes.asPairs() = prayers.map { it.key to it.time }

    @Test
    fun everyPrayerGetsItsOwnTimeAndAdjustment() {
        val offsets = mapOf("Fajr" to 1, "Dhuhr" to -2, "Asr" to 3, "Maghrib" to -4, "Isha" to 5)
        val times = stored.copy(offsets = offsets).on(day)!!
        assertEquals(
            listOf("Fajr" to "05:12", "Dhuhr" to "13:28", "Asr" to "17:03", "Maghrib" to "19:56", "Isha" to "21:55"),
            times.asPairs()
        )
        assertEquals("05:10", times.tomorrowFajr)
    }

    @Test
    fun withoutAdjustmentsNothingChanges() {
        val times = stored.on(day)!!
        assertEquals(
            listOf("Fajr" to "05:11", "Dhuhr" to "13:30", "Asr" to "17:00", "Maghrib" to "20:00", "Isha" to "21:50"),
            times.asPairs()
        )
        assertEquals("05:09", times.tomorrowFajr)
        assertEquals(PRAYER_KEYS, times.prayers.map { it.key })
    }

    /** What the home screen, the screensaver and the alarms use after midnight, until the new times are there. */
    @Test
    fun onTheNextDayTheFajrFetchedForItIsUsed() {
        val times = stored.copy(offsets = mapOf("Fajr" to 2)).on(day.plusDays(1))!!
        assertEquals("05:11", times.prayers.first().time)
        assertEquals("13:30", times.prayers[1].time)
        assertNull(times.tomorrowFajr)
    }

    @Test
    fun oldTimesWithoutANextFajrAreKept() {
        assertEquals("05:11", stored.copy(nextDayFajr = null).on(day.plusDays(1))!!.prayers.first().time)
    }

    @Test
    fun nothingStoredMeansNoTimes() = assertNull(StoredTimes(date = "2027-04-01").on(day))
}
