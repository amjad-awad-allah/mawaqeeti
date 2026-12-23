package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings
import org.junit.Assert.assertEquals
import org.junit.Test

class PrayerMapperTest {

    private val timings = Timings("05:00", "12:00", "15:00", "18:00", "19:30")

    @Test
    fun everyPrayerGetsItsOwnTimeAndAdjustment() {
        val offsets = PrayerMapper.buildOffsets(fajr = 1, dhuhr = -2, asr = 3, maghrib = -4, isha = 5)
        assertEquals(
            listOf("Fajr" to "05:01", "Dhuhr" to "11:58", "Asr" to "15:03", "Maghrib" to "17:56", "Isha" to "19:35"),
            PrayerMapper.build(timings, offsets).map { it.key to it.time }
        )
    }

    @Test
    fun everyPrayerGetsItsOwnPrayedMark() {
        PrayerMapper.build(timings).map(PrayerTime::key).forEach { prayed ->
            val marked = PrayerMapper.build(timings, states = mapOf(prayed to true)).filter { it.isPrayed }
            assertEquals(listOf(prayed), marked.map { it.key })
        }
    }

    @Test
    fun withoutAdjustmentsNothingChanges() = assertEquals(
        listOf(
            PrayerTime("Fajr", "05:00", false), PrayerTime("Dhuhr", "12:00", false),
            PrayerTime("Asr", "15:00", false), PrayerTime("Maghrib", "18:00", false),
            PrayerTime("Isha", "19:30", false)
        ),
        PrayerMapper.build(timings)
    )
}
