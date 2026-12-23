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
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.NextPrayer
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.util.hijriDateText
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.util.Locale

/** Shifts of the whole content, one per minute, so nothing burns into the panel. */
private val DriftSteps = listOf(
    0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1
)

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
            upcoming = currentState?.let { PrayerCalculator.nextPrayer(it.times, now) }
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }

    if (state != null) {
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
            // TVs report very different dp sizes, so sizes follow the real screen, not the density.
            val unit = minOf(maxWidth / 960, maxHeight / 540)
            val (driftX, driftY) = DriftSteps[(now.hour * 60 + now.minute) % DriftSteps.size]
            val next = PrayerCalculator.nextPrayer(state.times, now)

            Row(
                Modifier
                    .fillMaxSize()
                    .offset(x = unit * 12 * driftX, y = unit * 10 * driftY)
                    // Leaves room for the drift and for TVs that crop the picture edges
                    .padding(horizontal = unit * 60, vertical = unit * 40),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClockColumn(state, now, next, unit, Modifier.weight(1.3f))
                Spacer(Modifier.width(unit * 40))
                val prayers = state.times.on(now.toLocalDate())?.prayers.orEmpty()
                PrayerColumn(PrayerCalculator.withNext(prayers, next), next, unit, Modifier.weight(1f))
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
    modifier: Modifier
) {
    val locale = remember(state.languageCode) { Locale(state.languageCode) }
    val dateFormatter = remember(locale) { LocaleUtils.dateFormatter(locale) }
    val today = now.toLocalDate()
    val context = LocalContext.current
    val hijriDate = remember(today, context) { hijriDateText(context, today) }

    Column(modifier) {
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
            ScaledText(PrayerCalculator.countdown(now, next.at), unit * 44, Accent, FontWeight.Bold)
            if (state.times.date != today.toString()) {
                val updated = lastUpdateText(state.times.fetchedAt)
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
