package com.amjad.mawaqeeti.ui.screensaver

import com.amjad.mawaqeeti.util.NextPrayer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScreensaverStateTest {

    private fun at(hour: Int, minute: Int, second: Int = 0) =
        LocalDateTime.of(2026, 12, 31, hour, minute, second)

    @Test
    fun hasJustStarted_onlyInTheFirstMinute() {
        val asr = NextPrayer("Asr", at(14, 12))
        assertFalse(hasJustStarted(asr, at(14, 11, 59)))
        assertTrue(hasJustStarted(asr, at(14, 12)))
        assertTrue(hasJustStarted(asr, at(14, 12, 59)))
        assertFalse(hasJustStarted(asr, at(14, 13)))
    }
}
