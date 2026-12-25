package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.local.SavedLocation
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

/** Why the shown times may not be right, or will not be for long. */
enum class TimesNotice {
    NO_DATA,
    /** The TV's clock is behind the day of the times. Without power and internet some TVs lose the date. */
    WRONG_CLOCK,
    OTHER_CITY,
    /** For another calculation method, or another city of the same name. */
    OTHER_CHOICE,
    /** From an earlier day, and the clocks have changed since. */
    CLOCKS_CHANGED,
    VERY_OLD,
    OLD,
    TIME_ZONE,
    NO_SUNRISE,
    /** The times are right for as long as they are stored. */
    OFFLINE
}

object TimesStatus {
    /** From here on the times can be off by a quarter of an hour. */
    private const val VERY_OLD_DAYS = 7L

    /** @param selected the place the user wants, which can differ from the one the times are for. */
    fun notice(
        stored: StoredTimes,
        today: LocalDate,
        selected: SavedLocation,
        method: Int,
        online: Boolean,
        tvZone: ZoneId = ZoneId.systemDefault()
    ): TimesNotice? {
        val times = stored.asOf(today)
        return when {
            times.timings == null -> TimesNotice.NO_DATA
            // One day can be a trip to the west
            times.date != null && LocalDate.parse(times.date) > today.plusDays(1) -> TimesNotice.WRONG_CLOCK
            times.city != null && times.city != selected.city -> TimesNotice.OTHER_CITY
            isOtherChoice(times, selected.timesSource(method)) -> TimesNotice.OTHER_CHOICE
            times.date != today.toString() -> oldNotice(times.date?.let(LocalDate::parse), today, tvZone)
            isOtherTimeZone(times, today, tvZone) -> TimesNotice.TIME_ZONE
            hasNoSunrise(times) -> TimesNotice.NO_SUNRISE
            !online -> TimesNotice.OFFLINE
            else -> null
        }
    }

    /** The stored source ends with a version, which is of no interest here. */
    private fun isOtherChoice(times: StoredTimes, wanted: String): Boolean =
        times.source != null && times.source != wanted && !times.source.startsWith("$wanted|")

    private fun oldNotice(date: LocalDate?, today: LocalDate, tvZone: ZoneId): TimesNotice {
        fun offsetOn(day: LocalDate) = day.atTime(12, 0).atZone(tvZone).offset
        return when {
            date == null -> TimesNotice.OLD
            offsetOn(date) != offsetOn(today) -> TimesNotice.CLOCKS_CHANGED
            date <= today.minusDays(VERY_OLD_DAYS) -> TimesNotice.VERY_OLD
            else -> TimesNotice.OLD
        }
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
