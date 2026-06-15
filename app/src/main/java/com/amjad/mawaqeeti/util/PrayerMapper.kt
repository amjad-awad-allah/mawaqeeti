package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings

/**
 * Central factory for building the prayer list from raw API data.
 *
 * All business logic (alarms, notifications, DataStore) uses the stable
 * English [PrayerTime.key]. The UI layer translates this key to a
 * localized display name via LocaleUtils.getPrayerDisplayName().
 *
 * This eliminates the duplicated prayer-list construction that previously
 * existed in HomeViewModel, BootReceiver, and NotificationScheduler.
 */
object PrayerMapper {

    /**
     * Builds a [List<PrayerTime>] from raw [Timings], applying per-prayer
     * minute offsets and marking each prayer's prayed state.
     *
     * @param timings  Raw API timings from Aladhan
     * @param offsets  Map of English key → offset in minutes (defaults to 0 if absent)
     * @param states   Map of English key → isPrayed flag (defaults to false if absent)
     */
    fun build(
        timings: Timings,
        offsets: Map<String, Int> = emptyMap(),
        states: Map<String, Boolean> = emptyMap()
    ): List<PrayerTime> {
        return listOf(
            PrayerTime(
                key      = "Fajr",
                time     = PrayerCalculator.applyOffsets(timings.Fajr,    offsets["Fajr"]    ?: 0),
                isPrayed = states["Fajr"]    ?: false
            ),
            PrayerTime(
                key      = "Dhuhr",
                time     = PrayerCalculator.applyOffsets(timings.Dhuhr,   offsets["Dhuhr"]   ?: 0),
                isPrayed = states["Dhuhr"]   ?: false
            ),
            PrayerTime(
                key      = "Asr",
                time     = PrayerCalculator.applyOffsets(timings.Asr,     offsets["Asr"]     ?: 0),
                isPrayed = states["Asr"]     ?: false
            ),
            PrayerTime(
                key      = "Maghrib",
                time     = PrayerCalculator.applyOffsets(timings.Maghrib, offsets["Maghrib"] ?: 0),
                isPrayed = states["Maghrib"] ?: false
            ),
            PrayerTime(
                key      = "Isha",
                time     = PrayerCalculator.applyOffsets(timings.Isha,    offsets["Isha"]    ?: 0),
                isPrayed = states["Isha"]    ?: false
            )
        )
    }

    /**
     * Convenience builder that reads all offsets from a flat map with the
     * [DataStoreManager] offset keys (same English key names).
     */
    fun buildOffsets(
        fajr: Int, dhuhr: Int, asr: Int, maghrib: Int, isha: Int
    ): Map<String, Int> = mapOf(
        "Fajr"    to fajr,
        "Dhuhr"   to dhuhr,
        "Asr"     to asr,
        "Maghrib" to maghrib,
        "Isha"    to isha
    )
}
