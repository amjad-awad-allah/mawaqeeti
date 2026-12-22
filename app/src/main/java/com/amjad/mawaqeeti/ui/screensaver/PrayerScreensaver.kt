package com.amjad.mawaqeeti.ui.screensaver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.components.lastUpdateText
import com.amjad.mawaqeeti.util.LocaleUtils
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Accent = Color(0xFF64FFDA)

/** Shifts of the whole content, one per minute, so nothing burns into the panel. */
private val DriftSteps = listOf(
    0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1
)

@Composable
fun PrayerScreensaver(state: ScreensaverState, onPrayerTime: () -> Unit) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val currentState by rememberUpdatedState(state)
    val currentOnPrayerTime by rememberUpdatedState(onPrayerTime)

    LaunchedEffect(Unit) {
        var upcoming: NextPrayer? = null
        while (true) {
            now = LocalDateTime.now()
            upcoming?.let {
                if (currentState.notificationsEnabled && hasJustStarted(it, now)) currentOnPrayerTime()
            }
            upcoming = currentState.nextPrayer(now)
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }

    if (state.isLoaded) {
        ScreensaverContent(state, now)
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black))
    }
}

@Composable
fun ScreensaverContent(state: ScreensaverState, now: LocalDateTime) {
    // The dream has no Activity to apply the app language, so it is applied here.
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, state.languageCode) {
        LocaleUtils.applyLanguage(baseContext, state.languageCode)
    }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalLayoutDirection provides
            if (state.languageCode == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val landscape = maxWidth > maxHeight
            // TVs report very different dp sizes, so sizes follow the real screen, not the density.
            val unit = if (landscape) minOf(maxWidth / 960, maxHeight / 540)
                       else minOf(maxWidth / 480, maxHeight / 860)
            val (driftX, driftY) = DriftSteps[(now.hour * 60 + now.minute) % DriftSteps.size]
            val next = state.nextPrayer(now)

            val contentModifier = Modifier
                .fillMaxSize()
                .offset(x = unit * 12 * driftX, y = unit * 10 * driftY)
                // Leaves room for the drift and for TVs that crop the picture edges
                .padding(horizontal = unit * 60, vertical = unit * 40)

            if (landscape) {
                Row(contentModifier, verticalAlignment = Alignment.CenterVertically) {
                    ClockColumn(state, now, next, unit, Alignment.Start, Modifier.weight(1.3f))
                    Spacer(Modifier.width(unit * 40))
                    PrayerColumn(state.prayers, next, unit, Modifier.weight(1f))
                }
            } else {
                Column(
                    contentModifier,
                    verticalArrangement = Arrangement.spacedBy(unit * 40, Alignment.CenterVertically)
                ) {
                    ClockColumn(state, now, next, unit, Alignment.CenterHorizontally, Modifier.fillMaxWidth())
                    PrayerColumn(state.prayers, next, unit, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ClockColumn(
    state: ScreensaverState,
    now: LocalDateTime,
    next: NextPrayer?,
    unit: Dp,
    alignment: Alignment.Horizontal,
    modifier: Modifier
) {
    val locale = remember(state.languageCode) { Locale(state.languageCode) }
    val dateFormatter = remember(locale) {
        val comma = if (locale.language == "ar") "،" else ","
        DateTimeFormatter.ofPattern("EEEE$comma d MMMM yyyy", locale)
    }
    val hijriFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMMM yyyy", locale) }
    val today = now.toLocalDate()
    val hijriDate = remember(today, locale) {
        runCatching { HijrahDate.from(today).format(hijriFormatter) }.getOrNull()
    }

    Column(modifier, horizontalAlignment = alignment) {
        ScaledText(
            String.format(Locale.US, "%02d:%02d", now.hour, now.minute),
            unit * 120, Color.White, FontWeight.Bold
        )
        ScaledText(now.format(dateFormatter), unit * 24, Color.White.copy(alpha = 0.75f))
        if (hijriDate != null) {
            Spacer(Modifier.height(unit * 4))
            ScaledText(hijriDate, unit * 22, Accent.copy(alpha = 0.8f))
        }
        Spacer(Modifier.height(unit * 28))
        if (next != null) {
            ScaledText(
                stringResource(
                    R.string.next_prayer_label,
                    LocaleUtils.getPrayerDisplayName(LocalContext.current, next.key)
                ),
                unit * 22, Color.White.copy(alpha = 0.75f)
            )
            ScaledText(formatCountdown(now, next.at), unit * 44, Accent, FontWeight.Bold)
            if (state.storedDate != today.toString()) {
                val updated = lastUpdateText(state.lastFetchAt)
                ScaledText(
                    listOfNotNull(stringResource(R.string.notice_old), updated).joinToString("\n"),
                    unit * 16, Color(0xFFFFE3A0)
                )
            }
        } else {
            ScaledText(
                stringResource(R.string.screensaver_no_times),
                unit * 20, Color.White.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun PrayerColumn(
    prayers: List<PrayerTime>,
    next: NextPrayer?,
    unit: Dp,
    modifier: Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(unit * 8)) {
        prayers.forEach { prayer ->
            val isNext = prayer.key == next?.key
            val color = if (isNext) Accent else Color.White.copy(alpha = 0.8f)
            val weight = if (isNext) FontWeight.Bold else FontWeight.Normal
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (isNext) Accent.copy(alpha = 0.12f) else Color.Transparent,
                        RoundedCornerShape(unit * 16)
                    )
                    .padding(horizontal = unit * 20, vertical = unit * 12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScaledText(
                    LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer.key),
                    unit * 26, color, weight
                )
                ScaledText(prayer.time, unit * 26, color, weight)
            }
        }
    }
}

@Composable
private fun ScaledText(
    text: String,
    size: Dp,
    color: Color,
    weight: FontWeight = FontWeight.Normal
) {
    Text(
        text = text,
        color = color,
        fontWeight = weight,
        fontSize = with(LocalDensity.current) { size.toSp() },
        // Equal-width digits, so the countdown does not shake every second
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}
