package com.amjad.mawaqeeti.ui.screensaver

import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.util.PrayerMapper
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

data class ScreensaverState(
    val isLoaded: Boolean = false,
    val prayers: List<PrayerTime> = emptyList(),
    val nextDayFajr: String? = null,
    val languageCode: String = "en",
    val notificationsEnabled: Boolean = false,
    /** The day the times are for (yyyy-MM-dd), and when they were fetched. */
    val storedDate: String? = null,
    val lastFetchAt: Long? = null
)

data class NextPrayer(val key: String, val at: LocalDateTime)

fun DataStoreManager.screensaverState(gson: Gson): Flow<ScreensaverState> {
    val offsets = combine(
        fajrOffset, dhuhrOffset, asrOffset, maghribOffset, ishaOffset
    ) { fajr, dhuhr, asr, maghrib, isha ->
        PrayerMapper.buildOffsets(fajr, dhuhr, asr, maghrib, isha)
    }
    return combine(
        prayerTimesJson, nextDayFajrTime, offsets, languageCode, notificationsEnabled
    ) { json, nextFajr, offsetMap, language, notifications ->
        ScreensaverState(
            isLoaded = true,
            prayers = json
                ?.let { PrayerMapper.build(gson.fromJson(it, Timings::class.java), offsetMap) }
                .orEmpty(),
            nextDayFajr = nextFajr?.let {
                PrayerCalculator.applyOffsets(it, offsetMap["Fajr"] ?: 0)
            },
            languageCode = language,
            notificationsEnabled = notifications
        )
    }.combine(combine(lastUpdateDate, lastFetchAt, ::Pair)) { state, (date, fetchedAt) ->
        state.copy(storedDate = date, lastFetchAt = fetchedAt)
    }
}

/** The next prayer after [now]. After the last one this is tomorrow's Fajr. */
fun ScreensaverState.nextPrayer(now: LocalDateTime): NextPrayer? {
    if (prayers.isEmpty() && nextDayFajr == null) return null
    val (prayer, isNextDay) = PrayerCalculator.findNextPrayer(prayers, nextDayFajr, now.toLocalTime())
    val date = now.toLocalDate().plusDays(if (isNextDay) 1 else 0)
    return NextPrayer(prayer.key, date.atTime(LocalTime.parse(prayer.time)))
}

/** True just after [prayer] starts, but not when it was missed, e.g. after a clock change. */
fun hasJustStarted(prayer: NextPrayer, now: LocalDateTime): Boolean =
    !now.isBefore(prayer.at) && Duration.between(prayer.at, now).seconds < 60

fun formatCountdown(now: LocalDateTime, target: LocalDateTime): String {
    val total = Duration.between(now, target).seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d:%02d", total / 3600, total / 60 % 60, total % 60)
}
