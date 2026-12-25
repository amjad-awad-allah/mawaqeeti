package com.amjad.mawaqeeti.ui.screensaver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.amjad.mawaqeeti.ui.dashboard.PrayerDisplay
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.NextPrayer
import com.amjad.mawaqeeti.util.PrayerCalculator
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** @param state null until the settings are read. */
@Composable
fun PrayerScreensaver(state: ScreensaverState?, onPrayerTime: () -> Unit) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val currentState by rememberUpdatedState(state)
    val currentOnPrayerTime by rememberUpdatedState(onPrayerTime)

    LaunchedEffect(Unit) {
        var upcoming: NextPrayer? = null
        while (true) {
            now = LocalDateTime.now()
            upcoming?.let {
                if (currentState?.notificationsEnabled == true && hasJustStarted(it, now)) currentOnPrayerTime()
            }
            upcoming = currentState?.let { PrayerCalculator.nextPrayer(it.facts.storedTimes, now) }
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }

    if (state != null) {
        ScreensaverContent(state, now)
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black))
    }
}

/**
 * The same picture as the display mode. It can stay for many hours with nobody watching, so to
 * spare the panel it is darker and moves further.
 */
@Composable
fun ScreensaverContent(state: ScreensaverState, now: LocalDateTime) {
    // The dream has no Activity to apply the app language, so it is applied here.
    val language = state.facts.language
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, language) { LocaleUtils.applyLanguage(baseContext, language) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // TVs report very different dp sizes. The picture is made for 960 x 540, so it is scaled to fit.
        val scale = minOf(constraints.maxWidth / 960f, constraints.maxHeight / 540f)
        CompositionLocalProvider(
            LocalContext provides localizedContext,
            LocalConfiguration provides localizedContext.resources.configuration,
            LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalDensity provides Density(scale)
        ) {
            PrayerDisplay(state.facts.stateAt(now), now, state.background, shift = DpOffset(24.dp, 12.dp))
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
    }
}
