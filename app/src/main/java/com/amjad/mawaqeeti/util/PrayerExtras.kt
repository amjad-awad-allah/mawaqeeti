package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.data.model.Timings
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** The prayer whose iqama is coming up. */
data class IqamaCountdown(val prayerKey: String, val secondsLeft: Long)

object Iqama {
    val DEFAULT_MINUTES = mapOf("Fajr" to 20, "Dhuhr" to 15, "Asr" to 15, "Maghrib" to 10, "Isha" to 15)
    const val MAX_MINUTES = 60

    /** @param minutes from the adhan to the iqama, by prayer key. 0 means no countdown. */
    fun countdown(prayers: List<PrayerTime>, minutes: Map<String, Int>, now: LocalTime): IqamaCountdown? =
        prayers.mapNotNull { prayer ->
            val length = (minutes[prayer.key] ?: 0) * 60L
            // Counts on past midnight
            val sinceAdhan = Math.floorMod(
                Duration.between(LocalTime.parse(prayer.time), now).seconds, 24 * 60 * 60L
            )
            if (sinceAdhan < length) IqamaCountdown(prayer.key, length - sinceAdhan) else null
        }.minByOrNull { (minutes[it.prayerKey] ?: 0) * 60L - it.secondsLeft }
}

enum class RamadanMode {
    AUTO, ON, OFF;

    companion object {
        fun of(name: String?): RamadanMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

data class RamadanTimes(val imsak: String, val iftar: String)

object Ramadan {
    private const val HIJRI_RAMADAN = 9
    private const val IMSAK_BEFORE_FAJR = 10

    fun isActive(mode: RamadanMode, today: LocalDate): Boolean = when (mode) {
        RamadanMode.ON -> true
        RamadanMode.OFF -> false
        RamadanMode.AUTO -> runCatching {
            HijrahDate.from(today).get(ChronoField.MONTH_OF_YEAR) == HIJRI_RAMADAN
        }.getOrDefault(false)
    }

    /** Imsak follows the Fajr adjustment, and iftar is the adjusted Maghrib. */
    fun times(timings: Timings, offsets: Map<String, Int>): RamadanTimes {
        val fajrOffset = offsets["Fajr"] ?: 0
        val imsak = timings.Imsak?.let { PrayerCalculator.applyOffsets(it, fajrOffset) }
            ?: PrayerCalculator.applyOffsets(timings.Fajr, fajrOffset - IMSAK_BEFORE_FAJR)
        return RamadanTimes(imsak, PrayerCalculator.applyOffsets(timings.Maghrib, offsets["Maghrib"] ?: 0))
    }
}

/** Why the shown times may not be right. */
enum class TimesNotice { NO_DATA, OTHER_CITY, OLD, TIME_ZONE, NO_SUNRISE, OFFLINE }

object TimesStatus {
    /** @param selectedCity the city the user wants, which can differ from the one the times are for. */
    fun notice(
        times: StoredTimes,
        today: LocalDate,
        selectedCity: String,
        online: Boolean,
        tvZone: ZoneId = ZoneId.systemDefault()
    ): TimesNotice? = when {
        times.timings == null -> TimesNotice.NO_DATA
        times.city != null && times.city != selectedCity -> TimesNotice.OTHER_CITY
        times.date != today.toString() -> TimesNotice.OLD
        isOtherTimeZone(times, today, tvZone) -> TimesNotice.TIME_ZONE
        hasNoSunrise(times) -> TimesNotice.NO_SUNRISE
        !online -> TimesNotice.OFFLINE
        else -> null
    }

    /** At noon, because on the day the clocks change the difference to UTC is another one before that. */
    private fun isOtherTimeZone(times: StoredTimes, today: LocalDate, tvZone: ZoneId): Boolean =
        times.utcOffset != null && ZoneOffset.of(times.utcOffset) != today.atTime(12, 0).atZone(tvZone).offset

    /**
     * In the far north the sun stays up for weeks in summer, and down in winter. The API then gives
     * the same minute for sunrise and sunset, and the prayers around them are not real times.
     */
    private fun hasNoSunrise(times: StoredTimes): Boolean =
        times.timings?.Sunrise != null && times.timings.Sunrise == times.timings.Sunset
}
