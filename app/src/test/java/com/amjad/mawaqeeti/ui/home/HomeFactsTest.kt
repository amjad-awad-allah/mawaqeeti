package com.amjad.mawaqeeti.ui.home

import com.amjad.mawaqeeti.data.local.SavedLocation
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.IqamaCountdown
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.RamadanTimes
import com.amjad.mawaqeeti.util.TimesNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/** What the home screen shows, second by second. */
class HomeFactsTest {

    private val facts = HomeFacts(
        times = StoredTimes(
            Timings("06:10", "12:30", "14:20", "16:30", "18:20", Sunrise = "08:00", Imsak = "06:00"),
            nextDayFajr = "06:11", date = "2026-12-31", city = "Gaza", fetchedAt = 99L, offsets = mapOf("Asr" to 1)
        ),
        location = SavedLocation("Gaza", "غزة", "Palestine", "PS", 31.5, 34.4),
        language = "ar",
        lavaMode = "FULL",
        online = true,
        ramadanMode = RamadanMode.OFF,
        iqamaMinutes = Iqama.DEFAULT_MINUTES,
        adhkar = DhikrKind.entries.toSet()
    )

    private fun HomeFacts.at(time: String) = stateAt(LocalDateTime.parse(time))

    @Test
    fun anOrdinaryMoment() {
        val state = facts.at("2026-12-31T12:00:00")
        assertEquals("Dhuhr", state.nextPrayer!!.key)
        assertEquals("00:30:00", state.timeLeft)
        assertEquals(listOf("06:10", "12:30", "14:21", "16:30", "18:20"), state.prayers.map { it.time })
        assertEquals("08:00", state.sunrise)
        assertEquals("غزة", state.cityName)
        assertEquals("FULL", state.lavaMode)
        assertEquals(99L, state.lastFetchAt)
        assertNull(state.notice)
        assertNull(state.iqama)
        assertNull(state.ramadan)
    }

    @Test
    fun atTheAdhanTheNextPrayerAndTheIqamaTakeOver() {
        val state = facts.at("2026-12-31T12:30:00")
        assertEquals("Asr", state.nextPrayer!!.key)
        assertEquals("01:51:00", state.timeLeft)
        assertEquals(IqamaCountdown("Dhuhr", 15 * 60), state.iqama)
    }

    /** The time that is marked as next must be the one that the countdown runs to. */
    @Test
    fun afterIshaTheNextFajrShowsTomorrowsTime() {
        assertEquals("06:10", facts.at("2026-12-31T18:19:59").prayers.first().time)
        val state = facts.at("2026-12-31T18:20:00")
        assertEquals(listOf("06:11", "12:30", "14:21", "16:30", "18:20"), state.prayers.map { it.time })
        assertEquals("11:51:00", state.timeLeft)
        assertEquals(IqamaCountdown("Isha", 15 * 60), state.iqama)
    }

    /** The TV can stay on all night without internet. */
    @Test
    fun afterMidnightTheScreenMovesOnWithoutNewTimes() {
        assertEquals("00:00:01", facts.at("2027-01-01T06:10:59").timeLeft)
        val state = facts.at("2027-01-01T00:00:00")
        assertEquals("06:11", state.prayers.first().time)
        assertEquals("06:11:00", state.timeLeft)
        assertEquals(TimesNotice.OLD, state.notice)
    }

    @Test
    fun ramadanTimesShowOnlyWhenWanted() {
        assertEquals(RamadanTimes("06:00", "16:30"), facts.copy(ramadanMode = RamadanMode.ON).at("2026-12-31T12:00").ramadan)
        assertNull(facts.copy(ramadanMode = RamadanMode.AUTO).at("2026-12-31T12:00").ramadan)
    }

    @Test
    fun theReasonForWrongTimesIsNamed() {
        assertEquals(TimesNotice.OFFLINE, facts.copy(online = false).at("2026-12-31T12:00").notice)
        val moved = facts.copy(location = facts.location.copy(city = "Essen", cityAr = null)).at("2026-12-31T12:00")
        assertEquals(TimesNotice.OTHER_CITY, moved.notice)
        assertEquals("Gaza", moved.timesCity)
        assertEquals("Essen", moved.cityName)
    }

    @Test
    fun beforeTheFirstFetchTheScreenSaysSo() {
        val state = facts.copy(times = StoredTimes()).at("2026-12-31T12:00")
        assertEquals(TimesNotice.NO_DATA, state.notice)
        assertNull(state.nextPrayer)
        assertEquals("", state.timeLeft)
        assertEquals("غزة", state.cityName)
        assertEquals("FULL", state.lavaMode)
    }

    /** The morning ones of another city, or before the first fetch, would come at the wrong time. */
    @Test
    fun adhkarFollowTheTimesOnlyWhenTheyAreForThisPlace() {
        fun HomeFacts.kind(time: String) = at(time).dhikr?.kind
        assertEquals(DhikrKind.MORNING, facts.kind("2026-12-31T07:00"))
        assertEquals(DhikrKind.EVENING, facts.kind("2026-12-31T15:00"))
        assertEquals(DhikrKind.AFTER_ADHAN, facts.kind("2026-12-31T12:30"))
        assertEquals(DhikrKind.MORNING, facts.copy(online = false).kind("2026-12-31T07:00"))
        assertEquals(DhikrKind.MORNING, facts.kind("2027-01-01T07:00")) // yesterday's times
        val moved = facts.copy(location = facts.location.copy(city = "Essen"))
        assertEquals(DhikrKind.GENERAL, moved.kind("2026-12-31T07:00"))
        assertEquals(DhikrKind.GENERAL, facts.copy(times = StoredTimes()).kind("2026-12-31T07:00"))
        assertNull(facts.copy(adhkar = emptySet()).at("2026-12-31T07:00").dhikr)
    }
}
