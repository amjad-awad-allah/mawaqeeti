package com.amjad.mawaqeeti.ui.screensaver

import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.util.NextPrayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Duration
import java.time.LocalDateTime

data class ScreensaverState(
    val times: StoredTimes,
    val languageCode: String,
    val notificationsEnabled: Boolean
)

val DataStoreManager.screensaverState: Flow<ScreensaverState>
    get() = combine(storedTimes, languageCode, notificationsEnabled, ::ScreensaverState)

/** True just after [prayer] starts, but not when it was missed, e.g. after a clock change. */
fun hasJustStarted(prayer: NextPrayer, now: LocalDateTime): Boolean =
    !now.isBefore(prayer.at) && Duration.between(prayer.at, now).seconds < 60
