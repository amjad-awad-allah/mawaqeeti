package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.AdhkarTexts
import com.amjad.mawaqeeti.data.model.Dhikr
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.PrayerTime
import java.time.LocalTime

data class DhikrNow(val kind: DhikrKind, val dhikr: Dhikr)

object Adhkar {
    const val SECONDS_EACH = 45

    /** How long the adhkar after the adhan show for a prayer without an iqama countdown. */
    private const val MINUTES_WITHOUT_IQAMA = 15

    /**
     * @param prayers empty if the times cannot be trusted. Then only the general adhkar show, so
     * that the morning ones never appear at the wrong time.
     * @param sunrise null if it is not known, and then there are no morning adhkar.
     * @param enabled the kinds that the user wants. The time of another one goes to the general adhkar.
     */
    fun at(
        now: LocalTime,
        prayers: List<PrayerTime>,
        sunrise: String?,
        iqamaMinutes: Map<String, Int>,
        enabled: Set<DhikrKind>
    ): DhikrNow? {
        val (kind, seconds) = DhikrKind.entries.filter { it in enabled }.firstNotNullOfOrNull { kind ->
            val since = when (kind) {
                DhikrKind.AFTER_ADHAN -> sinceAdhan(now, prayers, iqamaMinutes)
                DhikrKind.MORNING -> sinceStart(now, prayers.timeOf("Fajr"), sunrise)
                DhikrKind.EVENING -> sinceStart(now, prayers.timeOf("Asr"), prayers.timeOf("Maghrib"))
                DhikrKind.GENERAL -> now.toSecondOfDay().toLong()
            }
            since?.let { kind to it }
        } ?: return null
        val texts = AdhkarTexts.of(kind)
        return DhikrNow(kind, texts[(seconds / SECONDS_EACH % texts.size).toInt()])
    }

    private fun List<PrayerTime>.timeOf(prayer: String) = firstOrNull { it.key == prayer }?.time

    private fun sinceAdhan(now: LocalTime, prayers: List<PrayerTime>, iqamaMinutes: Map<String, Int>): Long? {
        val minutes = prayers.associate { prayer ->
            prayer.key to ((iqamaMinutes[prayer.key] ?: 0).takeIf { it > 0 } ?: MINUTES_WITHOUT_IQAMA)
        }
        return Iqama.countdown(prayers, minutes, now)?.let { minutes.getValue(it.prayerKey) * 60L - it.secondsLeft }
    }

    /** Seconds since [start], or null outside of [start] to [end]. */
    private fun sinceStart(now: LocalTime, start: String?, end: String?): Long? {
        if (start == null || end == null) return null
        val from = LocalTime.parse(start)
        if (now < from || now >= LocalTime.parse(end)) return null
        return (now.toSecondOfDay() - from.toSecondOfDay()).toLong()
    }
}
