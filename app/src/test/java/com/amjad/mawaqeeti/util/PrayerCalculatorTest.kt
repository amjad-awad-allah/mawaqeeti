package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalTime

class PrayerCalculatorTest {

    private val day = listOf(
        PrayerTime("Fajr", "06:10", isPrayed = true), PrayerTime("Dhuhr", "12:30"), PrayerTime("Asr", "14:20"),
        PrayerTime("Maghrib", "16:30"), PrayerTime("Isha", "18:20", isPrayed = true)
    )
    private val lateIsha = day.dropLast(1) + PrayerTime("Isha", "00:05")

    private fun next(now: String, prayers: List<PrayerTime> = day, nextDayFajr: String? = "06:11") =
        PrayerCalculator.findNextPrayer(prayers, nextDayFajr, LocalTime.parse(now))
            .let { (prayer, isNextDay) -> Triple(prayer.key, prayer.time, isNextDay) }

    private fun active(now: String, prayers: List<PrayerTime> = day) =
        PrayerCalculator.findActivePrayer(prayers, LocalTime.parse(now))?.key

    @Test
    fun nextPrayerIsTheFirstOneAhead() {
        assertEquals(Triple("Fajr", "06:10", false), next("00:00"))
        assertEquals(Triple("Dhuhr", "12:30", false), next("10:00"))
        assertEquals(Triple("Dhuhr", "12:30", false), next("12:29:59"))
    }

    @Test
    fun aPrayerIsNoLongerNextOnceItStarts() {
        assertEquals(Triple("Asr", "14:20", false), next("12:30"))
        assertEquals(Triple("Fajr", "06:11", true), next("18:20"))
    }

    @Test
    fun tomorrowsFajrFallsBackToTodaysAndThenToAGuess() {
        assertEquals(Triple("Fajr", "06:10", true), next("23:00", nextDayFajr = null))
        assertEquals(Triple("Fajr", "04:30", true), next("23:00", prayers = emptyList(), nextDayFajr = null))
    }

    @Test
    fun ishaAfterMidnightIsNotSkipped() {
        assertEquals(Triple("Isha", "00:05", true), next("23:00", lateIsha))
        assertEquals(Triple("Isha", "00:05", false), next("00:01", lateIsha))
    }

    @Test
    fun tomorrowsPrayerIsNotMarkedAsPrayed() {
        val isha = day.map { if (it.key == "Isha") it.copy(time = "00:05") else it }
        assertFalse(PrayerCalculator.findNextPrayer(isha, "06:11", LocalTime.of(23, 0)).first.isPrayed)
        assertFalse(PrayerCalculator.findNextPrayer(day, "06:11", LocalTime.of(23, 0)).first.isPrayed)
    }

    @Test
    fun aPrayerIsActiveUntilTheNextOneStarts() {
        assertNull(active("06:09:59"))
        assertEquals("Fajr", active("06:10"))
        assertEquals("Fajr", active("12:29:59"))
        assertEquals("Dhuhr", active("12:30"))
        assertEquals("Isha", active("23:59"))
    }

    @Test
    fun maghribStaysActiveWhenIshaIsAfterMidnight() {
        assertEquals("Maghrib", active("23:30", lateIsha))
        assertEquals("Isha", active("00:06", lateIsha))
        assertEquals("Fajr", active("06:30", lateIsha))
    }

    @Test
    fun timeRemainingIsCountedToTheSecond() {
        fun left(prayer: String, isNextDay: Boolean, now: String) =
            PrayerCalculator.calculateTimeRemaining(prayer, isNextDay, LocalTime.parse(now))
        assertEquals("02:29:59", left("12:30", false, "10:00:01"))
        assertEquals("00:00:01", left("12:30", false, "12:29:59"))
        assertEquals("07:11:00", left("06:11", true, "23:00"))
        assertEquals("00:05:00", left("00:05", true, "23:59:59.5"))
        // The prayer can start between looking it up and counting
        assertEquals("00:00:00", left("12:30", false, "12:30:00.2"))
    }

    @Test
    fun offsetsMoveTheTime() {
        assertEquals("12:05", PrayerCalculator.applyOffsets("12:00", 5))
        assertEquals("11:55", PrayerCalculator.applyOffsets("12:00", -5))
        assertEquals("12:00", PrayerCalculator.applyOffsets("12:00", 0))
        assertEquals("00:03", PrayerCalculator.applyOffsets("23:58", 5))
    }

    @Test
    fun progressCountsThePrayedOnes() {
        val states = mapOf("Fajr" to true, "Dhuhr" to false, "Asr" to true)
        assertEquals(2, PrayerCalculator.getProgress(states))
        assertEquals(0.4f, PrayerCalculator.getProgressPercentage(states), 0f)
        assertEquals(0, PrayerCalculator.getProgress(emptyMap<String, Boolean>()))
    }
}
