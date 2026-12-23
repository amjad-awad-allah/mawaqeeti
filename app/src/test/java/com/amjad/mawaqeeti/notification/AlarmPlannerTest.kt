package com.amjad.mawaqeeti.notification

import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.util.PrayerMapper
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class AlarmPlannerTest {

    private val prayers = listOf(
        PrayerTime("Fajr", "06:10"),
        PrayerTime("Dhuhr", "12:30"),
        PrayerTime("Asr", "14:20"),
        PrayerTime("Maghrib", "16:30"),
        PrayerTime("Isha", "18:20")
    )

    private fun at(text: String) = LocalDateTime.parse(text)

    private fun List<PlannedAlarm>.time(key: String, phase: Int) =
        single { it.prayerKey == key && it.minutesBefore == phase }.at

    @Test
    fun everyPrayerAndPhaseAlwaysHasOneFutureAlarm() {
        var now = at("2026-12-22T00:00")
        repeat(48 * 4) {
            val plan = AlarmPlanner.plan(prayers, now)
            assertEquals(11, plan.size)
            assertTrue(plan.all { it.at.isAfter(now) })
            now = now.plusMinutes(15)
        }
    }

    @Test
    fun oneReminderPerPrayerAndOneMoreForFriday() {
        val phases = AlarmPlanner.plan(prayers, at("2026-12-22T00:00")).groupBy({ it.prayerKey }, { it.minutesBefore })
        listOf("Fajr", "Asr", "Maghrib", "Isha").forEach { assertEquals(listOf(15, 0), phases[it]) }
        assertEquals(listOf(60, 15, 0), phases["Dhuhr"])
    }

    @Test
    fun followingTheAlarmsAloneRingsEveryAdhanForAWeek() {
        // Reschedule only when an alarm fires, as on a TV nobody touches
        var now = at("2026-12-22T00:00")
        val end = now.plusDays(7)
        var adhans = 0
        while (true) {
            val next = AlarmPlanner.plan(prayers, now).minByOrNull { it.at }!!
            if (next.at.isAfter(end)) break
            if (next.minutesBefore == 0) adhans++
            now = next.at
        }
        assertEquals(35, adhans)
    }

    @Test
    fun alarmThatJustFiredMovesToTomorrow() {
        val plan = AlarmPlanner.plan(prayers, at("2026-12-22T12:30"))
        assertEquals(at("2026-12-23T12:30"), plan.time("Dhuhr", 0))
        assertEquals(at("2026-12-22T14:20"), plan.time("Asr", 0))
    }

    @Test
    fun prayedPrayerSkipsTodayButNotTomorrow() {
        val marked = prayers.map { if (it.key == "Isha") it.copy(isPrayed = true) else it }
        val plan = AlarmPlanner.plan(marked, at("2026-12-22T15:00"))
        assertEquals(at("2026-12-23T18:20"), plan.time("Isha", 0))
    }

    @Test
    fun reminderCanFallOnTheEveningBefore() {
        val early = listOf(PrayerTime("Fajr", "00:10"))
        assertEquals(at("2026-06-20T23:55"), AlarmPlanner.plan(early, at("2026-06-20T20:00")).time("Fajr", 15))
        assertEquals(at("2026-06-21T23:55"), AlarmPlanner.plan(early, at("2026-06-20T23:58")).time("Fajr", 15))
    }

    @Test
    fun usesTomorrowsFajrWhenKnown() {
        val plan = AlarmPlanner.plan(prayers, at("2026-12-22T20:00"), tomorrowFajr = "06:11")
        assertEquals(at("2026-12-23T06:11"), plan.time("Fajr", 0))
        assertEquals(at("2026-12-23T05:56"), plan.time("Fajr", 15))
    }

    /** What is planned when the Fajr reminder fires and today's times are not fetched yet. */
    private fun planWithYesterdaysTimes(yesterdayFajr: String, todayFajr: String, now: String): List<PlannedAlarm> {
        val stored = Timings(yesterdayFajr, "13:30", "17:00", "20:00", "21:50")
        val timings = AlarmPlanner.timingsForToday(stored, nextDayFajr = todayFajr, storedForToday = false)
        return AlarmPlanner.plan(PrayerMapper.build(timings), at(now))
    }

    @Test
    fun fajrReminderDoesNotRepeatBeforeTodaysTimesAreFetched() {
        val plan = planWithYesterdaysTimes("05:11", "05:10", now = "2027-04-02T04:55")
        assertEquals(at("2027-04-03T04:55"), plan.time("Fajr", 15))
        assertEquals(at("2027-04-02T05:10"), plan.time("Fajr", 0))
    }

    @Test
    fun fajrIsNotEarlyBeforeTodaysTimesAreFetched() {
        val plan = planWithYesterdaysTimes("05:10", "05:12", now = "2027-09-10T04:57")
        assertEquals(at("2027-09-10T05:12"), plan.time("Fajr", 0))
    }

    @Test
    fun todaysOwnTimesAreKept() {
        val stored = Timings("05:10", "13:30", "17:00", "20:00", "21:50")
        assertEquals(stored, AlarmPlanner.timingsForToday(stored, "05:12", storedForToday = true))
        assertEquals(stored, AlarmPlanner.timingsForToday(stored, null, storedForToday = false))
    }

    private val iqama = mapOf("Fajr" to 20, "Dhuhr" to 15, "Asr" to 0, "Maghrib" to 10, "Isha" to 15)

    @Test
    fun iqamaComesAfterTheAdhan() {
        val plan = AlarmPlanner.plan(prayers, at("2026-12-22T12:30"), iqamaMinutes = iqama)
        assertEquals(at("2026-12-22T12:45"), plan.time("Dhuhr", AlarmPlanner.IQAMA))
        assertEquals(at("2026-12-23T06:30"), plan.time("Fajr", AlarmPlanner.IQAMA))
        assertTrue(plan.none { it.prayerKey == "Asr" && it.minutesBefore == AlarmPlanner.IQAMA })
        // Once it has rung, the next one is tomorrow's
        val after = AlarmPlanner.plan(prayers, at("2026-12-22T12:45"), iqamaMinutes = iqama)
        assertEquals(at("2026-12-23T12:45"), after.time("Dhuhr", AlarmPlanner.IQAMA))
    }

    @Test
    fun iqamaAfterMidnightIsNotLost() {
        val late = listOf(PrayerTime("Isha", "23:55"))
        val before = AlarmPlanner.plan(late, at("2026-06-20T23:55"), iqamaMinutes = iqama)
        assertEquals(at("2026-06-21T00:10"), before.time("Isha", AlarmPlanner.IQAMA))
        val after = AlarmPlanner.plan(late, at("2026-06-21T00:05"), iqamaMinutes = iqama)
        assertEquals(at("2026-06-21T00:10"), after.time("Isha", AlarmPlanner.IQAMA))
        assertEquals(at("2026-06-21T23:55"), after.time("Isha", 0))
    }

    @Test
    fun prayedPrayerHasNoIqamaToday() {
        val marked = prayers.map { it.copy(isPrayed = it.key == "Dhuhr") }
        val plan = AlarmPlanner.plan(marked, at("2026-12-22T12:35"), iqamaMinutes = iqama)
        assertEquals(at("2026-12-23T12:45"), plan.time("Dhuhr", AlarmPlanner.IQAMA))
    }
}
