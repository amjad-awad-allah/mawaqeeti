package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.local.SavedLocation
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.StoredDay
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.notification.AlarmReceiver
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test
import java.text.Bidi
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

class PrayerExtrasTest {

    private val anyTimes = Timings("05:00", "12:00", "15:00", "18:00", "19:30")
    private val prayers = listOf(
        PrayerTime("Fajr", "06:10"), PrayerTime("Dhuhr", "12:30"), PrayerTime("Asr", "14:20"),
        PrayerTime("Maghrib", "16:30"), PrayerTime("Isha", "23:50")
    )
    private val minutes = Iqama.DEFAULT_MINUTES

    private fun iqama(time: String, m: Map<String, Int> = minutes) =
        Iqama.countdown(prayers, m, LocalTime.parse(time))

    @Test
    fun iqamaCountsFromTheAdhan() {
        assertNull(iqama("12:29:59"))
        assertEquals(IqamaCountdown("Dhuhr", 15 * 60), iqama("12:30:00"))
        assertEquals(IqamaCountdown("Dhuhr", 1), iqama("12:44:59"))
        assertNull(iqama("12:45:00"))
    }

    @Test
    fun iqamaGoesOnAfterMidnight() =
        assertEquals(IqamaCountdown("Isha", 4 * 60), iqama("00:01:00"))

    @Test
    fun zeroMinutesMeansNoCountdown() =
        assertNull(iqama("12:31:00", minutes + ("Dhuhr" to 0)))

    @Test
    fun theLaterPrayerWinsWhenTwoOverlap() =
        assertEquals("Asr", iqama("14:21:00", mapOf("Dhuhr" to 120, "Asr" to 10))!!.prayerKey)

    @Test
    fun ramadanIsFoundFromTheHijriDate() {
        // Umm al-Qura: Ramadan 1447 began on 18 February 2026
        assertTrue(Ramadan.isActive(RamadanMode.AUTO, LocalDate.of(2026, 2, 25)))
        assertFalse(Ramadan.isActive(RamadanMode.AUTO, LocalDate.of(2026, 12, 22)))
        assertTrue(Ramadan.isActive(RamadanMode.ON, LocalDate.of(2026, 12, 22)))
        assertFalse(Ramadan.isActive(RamadanMode.OFF, LocalDate.of(2026, 2, 25)))
    }

    @Test
    fun imsakFollowsTheFajrAdjustment() {
        val timings = Timings("05:00", "12:00", "15:00", "18:00", "19:30", Imsak = "04:50")
        assertEquals(RamadanTimes("04:52", "18:03"), Ramadan.times(timings, mapOf("Fajr" to 2, "Maghrib" to 3)))
        assertEquals(RamadanTimes("04:50", "18:00"), Ramadan.times(timings.copy(Imsak = null), emptyMap()))
    }

    @Test
    fun timesStoredByOlderVersionsStillLoad() {
        val old = """{"Fajr":"05:11","Dhuhr":"13:30","Asr":"17:00","Maghrib":"20:00","Isha":"21:50"}"""
        val timings = Gson().fromJson(old, Timings::class.java)
        assertNull(timings.Sunrise)
        assertEquals("05:01", Ramadan.times(timings, emptyMap()).imsak)
    }

    private val gaza = SavedLocation("Gaza", null, "Palestine", "PS", 31.5, 34.4)

    @Test
    fun noticeSaysTheMostImportantThing() {
        val today = LocalDate.of(2026, 12, 22)
        fun notice(has: Boolean = true, date: String = "2026-12-22", city: String? = "Gaza", online: Boolean = true) =
            TimesStatus.notice(StoredTimes(anyTimes.takeIf { has }, date = date, city = city), today, gaza, 3, online)
        assertNull(notice())
        assertNull(notice(city = null)) // stored by an older version
        assertEquals(TimesNotice.OFFLINE, notice(online = false))
        assertEquals(TimesNotice.OLD, notice(date = "2026-12-21", online = false))
        assertEquals(TimesNotice.OTHER_CITY, notice(city = "Essen", online = false))
        assertEquals(TimesNotice.NO_DATA, notice(has = false, online = false))
    }

    /** Without internet the times stay those of the old choice, although the name of the city is right. */
    @Test
    fun anotherMethodOrAnotherCityOfTheSameNameIsNamed() {
        fun notice(source: String?, method: Int = 3) = TimesStatus.notice(
            StoredTimes(anyTimes, date = "2026-12-22", city = "Gaza", source = source),
            LocalDate.of(2026, 12, 22), gaza, method, online = true
        )
        val stored = "Gaza|Palestine|31.5|34.4|3"
        assertEquals(stored, gaza.timesSource(3))
        assertNull(notice("$stored|2"))
        assertNull(notice("$stored|1")) // from before an update of the app
        assertNull(notice(stored))
        assertNull(notice(null))
        assertEquals(TimesNotice.OTHER_CHOICE, notice("$stored|2", method = 5))
        assertEquals(TimesNotice.OTHER_CHOICE, notice("${stored}1|2")) // method 31
        assertEquals(TimesNotice.OTHER_CHOICE, notice("Gaza|USA|33.0|-80.0|3|2"))
    }

    @Test
    fun theLongerWithoutInternetTheStrongerTheWarning() {
        fun notice(stored: String, today: String) = TimesStatus.notice(
            StoredTimes(anyTimes, date = stored, city = "Gaza"),
            LocalDate.parse(today), gaza, 3, online = false, tvZone = ZoneId.of("Europe/Berlin")
        )
        assertEquals(TimesNotice.OLD, notice("2026-12-01", "2026-12-02"))
        assertEquals(TimesNotice.OLD, notice("2026-12-01", "2026-12-07"))
        assertEquals(TimesNotice.VERY_OLD, notice("2026-12-01", "2026-12-08"))
        // The clocks change on 28 March 2027 and on 31 October 2027
        assertEquals(TimesNotice.OLD, notice("2027-03-26", "2027-03-27"))
        assertEquals(TimesNotice.CLOCKS_CHANGED, notice("2027-03-27", "2027-03-28"))
        assertEquals(TimesNotice.CLOCKS_CHANGED, notice("2027-10-01", "2027-11-10"))
    }

    @Test
    fun storedDaysNeedNoWarningUntilTheyRunOut() {
        val stored = StoredTimes(
            anyTimes, date = "2027-03-27", city = "Gaza", utcOffset = "+01:00",
            laterDays = listOf(StoredDay("2027-03-28", anyTimes, "+02:00"), StoredDay("2027-03-29", anyTimes, "+02:00"))
        )
        fun notice(today: String, online: Boolean = false) = TimesStatus.notice(
            stored, LocalDate.parse(today), gaza, 3, online, tvZone = ZoneId.of("Europe/Berlin")
        )
        assertEquals(TimesNotice.OFFLINE, notice("2027-03-27"))
        assertEquals(TimesNotice.OFFLINE, notice("2027-03-28")) // the clocks have changed, but these times know
        assertNull(notice("2027-03-29", online = true))
        assertEquals(TimesNotice.OLD, notice("2027-03-30"))
        assertEquals(TimesNotice.VERY_OLD, notice("2027-04-05"))
        assertEquals(TimesNotice.CLOCKS_CHANGED, notice("2027-11-05"))
    }

    /** Without power and internet some TVs start with the day they were made. */
    @Test
    fun aClockBehindTheTimesIsNamed() {
        fun notice(today: String) = TimesStatus.notice(
            StoredTimes(anyTimes, date = "2026-12-22", city = "Essen"), LocalDate.parse(today), gaza, 3, online = false
        )
        assertEquals(TimesNotice.WRONG_CLOCK, notice("2015-01-01"))
        assertEquals(TimesNotice.WRONG_CLOCK, notice("2026-12-20"))
        assertEquals(TimesNotice.OTHER_CITY, notice("2026-12-21"))
    }

    @Test
    fun aTvInAnotherTimeZoneIsNamed() {
        fun notice(offset: String?, zone: String, date: String = "2026-12-22", day: String = date) = TimesStatus.notice(
            StoredTimes(anyTimes, date = date, city = "Gaza", utcOffset = offset),
            LocalDate.parse(day), gaza, 3, online = false, tvZone = ZoneId.of(zone)
        )
        assertEquals(TimesNotice.TIME_ZONE, notice("+02:00", "Europe/London"))
        assertEquals(TimesNotice.TIME_ZONE, notice("+05:45", "Asia/Kolkata"))
        // The same clock under another name is fine, and so are times stored by an older version
        assertEquals(TimesNotice.OFFLINE, notice("+02:00", "Africa/Cairo"))
        assertEquals(TimesNotice.OFFLINE, notice("+00:00", "UTC"))
        assertEquals(TimesNotice.OFFLINE, notice(null, "Europe/London"))
        // The clocks change on this day, and noon counts
        assertEquals(TimesNotice.OFFLINE, notice("+02:00", "Europe/Berlin", date = "2027-03-28"))
        // Yesterday's difference says nothing about today
        assertEquals(TimesNotice.CLOCKS_CHANGED, notice("+01:00", "Europe/Berlin", date = "2027-03-27", day = "2027-03-28"))
        assertEquals(TimesNotice.OLD, notice("+02:00", "Europe/London", day = "2026-12-23"))
    }

    /** Tromsø on 21 June and 21 December, and Oulu, where the sun sets for two hours, as the API gives them. */
    @Test
    fun aDayWithoutSunriseIsNamed() {
        fun notice(sunrise: String?, sunset: String?) = TimesStatus.notice(
            StoredTimes(anyTimes.copy(Sunrise = sunrise, Sunset = sunset), date = "2026-12-22", city = "Gaza"),
            LocalDate.parse("2026-12-22"), gaza, 3, online = true
        )
        assertEquals(TimesNotice.NO_SUNRISE, notice("00:46", "00:46"))
        assertEquals(TimesNotice.NO_SUNRISE, notice("11:42", "11:42"))
        assertNull(notice("02:18", "00:21"))
        assertNull(notice(null, null))
    }

    @Test
    fun methodFollowsTheCountryUnlessChosen() {
        val auto = CalculationMethods.AUTO
        assertEquals(4, CalculationMethods.resolve(auto, "SA"))
        assertEquals(13, CalculationMethods.resolve(auto, "TR"))
        assertEquals(3, CalculationMethods.resolve(auto, "DE"))
        assertEquals(3, CalculationMethods.resolve(auto, null))
        assertEquals(5, CalculationMethods.resolve(5, "SA"))
        // Every automatic method has a name in the settings
        java.util.Locale.getISOCountries().forEach {
            assertTrue(it, CalculationMethods.forCountry(it) in CalculationMethods.names)
        }
    }

    /** The numbers are the ones of api.aladhan.com/v1/methods. */
    @Test
    fun everyCountryWithItsOwnMethodGetsIt() {
        val expected = mapOf(
            "SA" to 4, "EG" to 5, "JO" to 23, "BH" to 8, "OM" to 8, "AE" to 16, "KW" to 9, "QA" to 10,
            "TN" to 18, "DZ" to 19, "MA" to 21, "TR" to 13, "FR" to 12, "PT" to 22, "RU" to 14,
            "US" to 2, "CA" to 2, "PK" to 1, "IN" to 1, "BD" to 1, "AF" to 1, "SG" to 11, "MY" to 17,
            "ID" to 20, "IR" to 7
        )
        val all = java.util.Locale.getISOCountries().associateWith(CalculationMethods::forCountry)
        assertEquals(expected, all.filterValues { it != 3 })
        assertEquals(R.string.method_makkah, CalculationMethods.nameOf(4))
        assertEquals(R.string.method_mwl, CalculationMethods.nameOf(99))
    }

    @Test
    fun ramadanModeIsReadFromItsStoredName() {
        RamadanMode.entries.forEach { assertEquals(it, RamadanMode.of(it.name)) }
        assertEquals(RamadanMode.AUTO, RamadanMode.of(null))
        assertEquals(RamadanMode.AUTO, RamadanMode.of("SOMETHING"))
    }

    @Test
    fun ramadanLastsFromItsFirstToItsLastDay() {
        val days = generateSequence(LocalDate.of(2026, 1, 1)) { it.plusDays(1) }.take(365)
            .filter { Ramadan.isActive(RamadanMode.AUTO, it) }.toList()
        assertEquals(LocalDate.of(2026, 2, 18), days.first())
        assertEquals(LocalDate.of(2026, 3, 19), days.last())
        assertEquals(30, days.size)
    }

    @Test
    fun theDateHasTheCommaOfItsLanguage() {
        val date = LocalDate.of(2026, 12, 23)
        assertEquals("الأربعاء، 23 ديسمبر 2026", date.format(LocaleUtils.dateFormatter(Locale("ar"))))
        assertEquals("Wednesday, 23 December 2026", date.format(LocaleUtils.dateFormatter(Locale("en"))))
    }

    /** Arabic text runs from right to left, but the sign belongs on the left of the number. */
    @Test
    fun theSignStaysLeftOfTheNumberInArabic() {
        for ((minutes, sign) in listOf(-2 to '-', 2 to '+')) {
            val text = "${LocaleUtils.sign(minutes)}2 د"
            val bidi = Bidi(text, Bidi.DIRECTION_RIGHT_TO_LEFT)
            val levels = ByteArray(text.length) { bidi.getLevelAt(it).toByte() }
            val shown = text.toList().toTypedArray<Any>()
            Bidi.reorderVisually(levels, 0, shown, 0, shown.size)
            assertTrue(shown.joinToString("").contains("${sign}2"))
        }
        assertEquals("", LocaleUtils.sign(0))
    }

    @Test
    fun countriesAreShownInTheAppLanguage() {
        assertEquals("فلسطين", Countries.displayName("PS", "ar"))
        assertEquals("Palestine", Countries.displayName("PS", "en"))
        assertEquals("ألمانيا", Countries.displayName("DE", "ar"))
        assertEquals("Germany", Countries.displayName("DE", "en"))
        assertEquals("DE", Countries.codeOf("de"))
        assertEquals("DE", Countries.codeOf("ألمانيا"))
    }

    @Test
    fun countriesSavedAsTextAreRecognised() {
        assertEquals("PS", Countries.codeOf("Palestine"))
        assertEquals("PS", Countries.codeOf("فلسطين"))
        assertEquals("DE", Countries.codeOf("Germany"))
        assertEquals("SA", Countries.codeOf(" saudi arabia "))
        assertNull(Countries.codeOf(""))
        assertNull(Countries.codeOf("Atlantis"))
    }

    @Test
    fun fridayReminderIsOnlyTheHourBeforeDhuhrOnFriday() {
        val friday = LocalDate.of(2026, 12, 25)
        assertTrue(AlarmReceiver.isFridayReminder("Dhuhr", 60, friday))
        assertFalse(AlarmReceiver.isFridayReminder("Dhuhr", 30, friday))
        assertFalse(AlarmReceiver.isFridayReminder("Asr", 60, friday))
        assertFalse(AlarmReceiver.isFridayReminder("Dhuhr", 60, friday.plusDays(1)))
    }
}
