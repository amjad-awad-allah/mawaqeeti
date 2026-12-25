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

    /** The clocks go forward in Berlin on 28 March 2027. */
    @Test
    fun theStoredDaysAreUsedOneByOneAndThenTheLastOne() {
        fun day(date: String, fajr: String, dhuhr: String, offset: String) =
            StoredDay(date, Timings(fajr, dhuhr, "16:00", "18:50", "20:30"), offset)
        val month = StoredTimes(
            Timings("04:30", "12:37", "16:00", "18:48", "20:28"), "04:28", "2027-03-26", utcOffset = "+01:00",
            offsets = mapOf("Fajr" to 1),
            laterDays = listOf(day("2027-03-27", "04:28", "12:36", "+01:00"), day("2027-03-28", "05:25", "13:36", "+02:00"))
        )
        fun fajrDhuhrNext(date: String) = month.on(LocalDate.parse(date))!!.let {
            listOf(it.prayers[0].time, it.prayers[1].time, it.tomorrowFajr)
        }
        assertEquals(listOf("04:31", "12:37", "04:29"), fajrDhuhrNext("2027-03-26"))
        assertEquals(listOf("04:29", "12:36", "05:26"), fajrDhuhrNext("2027-03-27"))
        assertEquals(listOf("05:26", "13:36", null), fajrDhuhrNext("2027-03-28"))
        assertEquals(listOf("05:26", "13:36", null), fajrDhuhrNext("2027-04-20"))
        assertEquals("04:29", fajrDhuhrNext("2015-01-01")[0]) // the TV lost its date

        assertEquals("2027-03-28", month.lastDate)
        assertEquals("2027-03-26", month.copy(laterDays = emptyList()).lastDate)
        val shifted = month.asOf(LocalDate.parse("2027-03-28"))
        assertEquals("+02:00", shifted.utcOffset)
        assertEquals("2027-03-28", shifted.date)
    }

    @Test
    fun nothingStoredMeansNoTimes() = assertNull(StoredTimes(date = "2027-04-01").on(day))
}
