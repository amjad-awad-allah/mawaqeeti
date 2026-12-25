package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.AdhkarTexts
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.DhikrKind.*
import com.amjad.mawaqeeti.data.model.PrayerTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class AdhkarTest {

    private val prayers = listOf("Fajr" to "06:10", "Dhuhr" to "12:30", "Asr" to "14:20", "Maghrib" to "16:30", "Isha" to "23:50")
        .map { (key, time) -> PrayerTime(key, time) }
    private val all = DhikrKind.entries.toSet()

    private fun at(
        time: String, enabled: Set<DhikrKind> = all, times: List<PrayerTime> = prayers,
        sunrise: String? = "08:00", iqama: Map<String, Int> = Iqama.DEFAULT_MINUTES
    ) = Adhkar.at(LocalTime.parse(time), times, sunrise, iqama, enabled)

    private fun assertKinds(vararg expected: Pair<String, DhikrKind>) =
        assertEquals(expected.toList(), expected.map { (time, _) -> time to at(time)!!.kind })

    @Test
    fun everyKindStartsAndEndsOnTheSecond() = assertKinds(
        "00:05:00" to GENERAL, // 15 minutes after an Isha that is close to midnight
        "00:04:59" to AFTER_ADHAN,
        "06:09:59" to GENERAL,
        "06:10:00" to AFTER_ADHAN,
        "06:29:59" to AFTER_ADHAN,
        "06:30:00" to MORNING,
        "07:59:59" to MORNING,
        "08:00:00" to GENERAL,
        "12:30:00" to AFTER_ADHAN,
        "12:45:00" to GENERAL,
        "14:19:59" to GENERAL,
        "14:20:00" to AFTER_ADHAN,
        "14:35:00" to EVENING,
        "16:29:59" to EVENING,
        "16:30:00" to AFTER_ADHAN,
        "16:40:00" to GENERAL,
        "23:59:59" to AFTER_ADHAN
    )

    @Test
    fun withoutAnIqamaTheyShowFor15Minutes() {
        val off = Iqama.DEFAULT_MINUTES + ("Fajr" to 0)
        assertEquals(AFTER_ADHAN, at("06:24:59", iqama = off)!!.kind)
        assertEquals(MORNING, at("06:25:00", iqama = off)!!.kind)
        assertEquals(AFTER_ADHAN, at("12:44:59", iqama = emptyMap())!!.kind)
    }

    @Test
    fun aKindThatIsOffGivesItsTimeToTheNextOne() {
        assertEquals(MORNING, at("06:10", all - AFTER_ADHAN)!!.kind)
        assertEquals(GENERAL, at("07:00", all - MORNING)!!.kind)
        assertEquals(GENERAL, at("15:00", all - EVENING)!!.kind)
        assertNull(at("10:00", all - GENERAL))
        assertNull(at("06:10", emptySet()))
    }

    @Test
    fun withoutTrustedTimesOnlyTheGeneralOnesShow() {
        assertEquals(GENERAL, at("06:10", times = emptyList())!!.kind)
        assertEquals(GENERAL, at("07:00", sunrise = null)!!.kind)
    }

    @Test
    fun theTextStaysFor45SecondsAndAllOfThemGetATurn() {
        val texts = AdhkarTexts.of(AFTER_ADHAN)
        assertEquals(texts[0], at("12:30:44")!!.dhikr)
        assertEquals(texts[1], at("12:30:45")!!.dhikr)
        assertEquals(texts, (0L until texts.size).map { at(LocalTime.parse("12:30").plusSeconds(45 * it).toString())!!.dhikr })
        assertEquals(texts[0], at(LocalTime.parse("12:30").plusSeconds(45L * texts.size).toString())!!.dhikr)
        // Isha at 23:50: midnight does not start it again
        assertEquals(texts[800 / 45 % texts.size], at("00:03:20")!!.dhikr)
    }

    @Test
    fun everyTextIsCompleteAndFitsTheCard() {
        DhikrKind.entries.forEach { kind ->
            val texts = AdhkarTexts.of(kind)
            assertTrue("$kind", texts.size >= 7)
            assertEquals("$kind has one twice", texts.size, texts.distinctBy { it.text }.size)
            texts.forEach {
                assertTrue(it.text, it.text.count { c -> c.isLetter() } in 10..130)
                assertTrue(it.text, it.translation.isNotBlank() && it.source.isNotBlank() && it.sourceEn.isNotBlank())
                assertTrue(it.text, it.count in setOf(1, 3, 100))
            }
        }
    }

    @Test
    fun morningAndEveningAreNotMixedUp() {
        assertTrue(AdhkarTexts.of(MORNING).none { it.text.startsWith("اللَّهُمَّ بِكَ أَمْسَيْنَا") })
        assertTrue(AdhkarTexts.of(EVENING).none { it.text.startsWith("اللَّهُمَّ بِكَ أَصْبَحْنَا") })
    }
}
