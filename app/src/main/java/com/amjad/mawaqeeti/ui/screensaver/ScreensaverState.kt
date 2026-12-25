package com.amjad.mawaqeeti.ui.screensaver

import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.ui.home.HomeFacts
import com.amjad.mawaqeeti.ui.home.homeFacts
import com.amjad.mawaqeeti.util.NetworkStatus
import com.amjad.mawaqeeti.util.NextPrayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Duration
import java.time.LocalDateTime

data class ScreensaverState(
    val facts: HomeFacts,
    /** The one of the display mode, see [DataStoreManager.displayBackground]. */
    val background: String,
    val notificationsEnabled: Boolean
)

fun screensaverState(dataStore: DataStoreManager, network: NetworkStatus): Flow<ScreensaverState> = combine(
    homeFacts(dataStore, network), dataStore.displayBackground, dataStore.notificationsEnabled, ::ScreensaverState
)

/** True just after [prayer] starts, but not when it was missed, e.g. after a clock change. */
fun hasJustStarted(prayer: NextPrayer, now: LocalDateTime): Boolean =
    !now.isBefore(prayer.at) && Duration.between(prayer.at, now).seconds < 60
