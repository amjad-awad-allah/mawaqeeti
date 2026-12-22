package com.amjad.mawaqeeti.ui.screensaver

import com.amjad.mawaqeeti.data.model.PrayerTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScreensaverStateTest {

    private val state = ScreensaverState(
        isLoaded = true,
        prayers = listOf(
            PrayerTime("Fajr", "06:10"),
            PrayerTime("Dhuhr", "12:32"),
            PrayerTime("Asr", "14:12"),
            PrayerTime("Maghrib", "16:28"),
            PrayerTime("Isha", "18:20")
        ),
        nextDayFajr = "06:11"
    )

    private fun at(hour: Int, minute: Int, second: Int = 0) =
        LocalDateTime.of(2026, 12, 31, hour, minute, second)

    @Test
    fun nextPrayer_duringDay_isTheFollowingPrayer() {
        assertEquals(NextPrayer("Asr", at(14, 12)), state.nextPrayer(at(12, 32)))
    }

    @Test
    fun nextPrayer_afterIsha_isTomorrowsFajr() {
        assertEquals(
            NextPrayer("Fajr", LocalDateTime.of(2027, 1, 1, 6, 11)),
            state.nextPrayer(at(23, 0))
        )
    }

    @Test
    fun nextPrayer_ishaPastMidnight_isNotSkipped() {
        val late = state.copy(prayers = state.prayers.map { if (it.key == "Isha") it.copy(time = "00:05") else it })
        val nextDay = LocalDateTime.of(2027, 1, 1, 0, 0)
        assertEquals(NextPrayer("Isha", nextDay.withMinute(5)), late.nextPrayer(at(23, 0)))
        assertEquals(NextPrayer("Isha", nextDay.withMinute(5)), late.nextPrayer(nextDay.withMinute(1)))
        assertEquals(NextPrayer("Fajr", nextDay.withHour(6).withMinute(10)), late.nextPrayer(nextDay.withMinute(5)))
        assertEquals(NextPrayer("Dhuhr", at(12, 32)), late.nextPrayer(at(10, 0)))
    }

    @Test
    fun nextPrayer_withoutTimes_isNull() {
        assertNull(ScreensaverState().nextPrayer(at(12, 0)))
    }

    @Test
    fun hasJustStarted_onlyInTheFirstMinute() {
        val asr = NextPrayer("Asr", at(14, 12))
        assertFalse(hasJustStarted(asr, at(14, 11, 59)))
        assertTrue(hasJustStarted(asr, at(14, 12)))
        assertFalse(hasJustStarted(asr, at(14, 13)))
    }

    @Test
    fun formatCountdown_crossesMidnight() {
        assertEquals("07:11:00", formatCountdown(at(23, 0), LocalDateTime.of(2027, 1, 1, 6, 11)))
    }
}
