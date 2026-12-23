package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.data.model.Timings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class PrayerCalculatorTest {

    private val stored = StoredTimes(
        timings = Timings("06:10", "12:30", "14:20", "16:30", "18:20"), nextDayFajr = "06:11", date = "2026-12-31"
    )
    private val lateIsha = stored.copy(offsets = mapOf("Isha" to 345)) // 00:05

    private fun next(now: String, times: StoredTimes = stored) =
        PrayerCalculator.nextPrayer(times, LocalDateTime.parse(now))?.let { it.key to it.at.toString() }

    @Test
    fun nextPrayerIsTheFirstOneAhead() {
        assertEquals("Fajr" to "2026-12-31T06:10", next("2026-12-31T00:00"))
        assertEquals("Dhuhr" to "2026-12-31T12:30", next("2026-12-31T10:00"))
        assertEquals("Dhuhr" to "2026-12-31T12:30", next("2026-12-31T12:29:59"))
    }

    @Test
    fun aPrayerIsNoLongerNextOnceItStarts() {
        assertEquals("Asr" to "2026-12-31T14:20", next("2026-12-31T12:30"))
        assertEquals("Fajr" to "2027-01-01T06:11", next("2026-12-31T18:20"))
    }

    @Test
    fun theDayCanChangeBeforeNewTimesAreFetched() {
        assertEquals("Fajr" to "2027-01-01T06:11", next("2027-01-01T00:00"))
        assertEquals("Dhuhr" to "2027-01-01T12:30", next("2027-01-01T06:11"))
        // Two days old, so the last known Fajr has to do
        assertEquals("Fajr" to "2027-01-03T06:11", next("2027-01-02T20:00"))
    }

    @Test
    fun tomorrowsFajrFallsBackToTodays() =
        assertEquals("Fajr" to "2027-01-01T06:10", next("2026-12-31T23:00", stored.copy(nextDayFajr = null)))

    @Test
    fun withoutTimesThereIsNoNextPrayer() = assertNull(next("2026-12-31T12:00", StoredTimes()))

    @Test
    fun ishaAfterMidnightIsNotSkipped() {
        assertEquals("Isha" to "2027-01-01T00:05", next("2026-12-31T23:00", lateIsha))
        assertEquals("Isha" to "2027-01-01T00:05", next("2027-01-01T00:01", lateIsha))
        assertEquals("Fajr" to "2027-01-01T06:11", next("2027-01-01T00:05", lateIsha))
    }

    @Test
    fun theCountdownIsExactToTheSecond() {
        fun left(now: String, target: String) =
            PrayerCalculator.countdown(LocalDateTime.parse(now), LocalDateTime.parse(target))
        assertEquals("02:29:59", left("2026-12-31T10:00:01", "2026-12-31T12:30"))
        assertEquals("00:00:01", left("2026-12-31T12:29:59", "2026-12-31T12:30"))
        assertEquals("07:11:00", left("2026-12-31T23:00", "2027-01-01T06:11"))
        assertEquals("00:00:00", left("2026-12-31T12:30:00.2", "2026-12-31T12:30"))
    }

    @Test
    fun offsetsMoveTheTime() {
        assertEquals("12:05", PrayerCalculator.applyOffsets("12:00", 5))
        assertEquals("11:55", PrayerCalculator.applyOffsets("12:00", -5))
        assertEquals("12:00", PrayerCalculator.applyOffsets("12:00", 0))
        assertEquals("00:03", PrayerCalculator.applyOffsets("23:58", 5))
    }
}
