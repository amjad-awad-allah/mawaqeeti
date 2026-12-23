package com.amjad.mawaqeeti.notification

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeGuardTest {

    private val now = 1_800_000_000_000L
    private fun isCloseIn(minutes: Double) = WakeGuardService.isClose(now + (minutes * 60_000).toLong(), now)

    @Test
    fun theLastTwoAlarmsBeforeTheAdhanAreCloseEnough() {
        assertTrue(isCloseIn(15.0))
        assertTrue(isCloseIn(20.0))
        assertTrue(isCloseIn(20.9)) // an alarm can come a moment early
        assertTrue(isCloseIn(0.01))
    }

    @Test
    fun earlierRemindersAndPastAdhansAreNot() {
        assertFalse(isCloseIn(21.01))
        assertFalse(isCloseIn(30.0))
        assertFalse(isCloseIn(0.0))
        assertFalse(isCloseIn(-1.0))
    }
}
