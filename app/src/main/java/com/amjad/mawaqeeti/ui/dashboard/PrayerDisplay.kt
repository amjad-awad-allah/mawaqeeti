package com.amjad.mawaqeeti.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.home.HomeUiState
import com.amjad.mawaqeeti.ui.home.SunriseRow
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.ui.theme.Panel
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.hijriDateText
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The height of a line of digits, as a part of the font size. */
private const val CLOCK_LINE = 1.2f

/**
 * The clock, dates, countdown, dhikr and times. The display mode and the screensaver both show it.
 *
 * @param background see DataStoreManager.displayBackground. Null until it is read.
 * @param shift how far everything moves every minute, see [burnInShift].
 * @param bottomRoom kept free below the content.
 */
@Composable
fun PrayerDisplay(
    uiState: HomeUiState,
    now: LocalDateTime,
    background: String?,
    shift: DpOffset,
    bottomRoom: Dp = 32.dp
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormatter = remember(locale) { DateTimeFormatter.ofPattern("HH:mm:ss", locale) }
    val dateFormatter = remember(locale) { LocaleUtils.dateFormatter(locale) }
    val today = now.toLocalDate()
    val hijriDate = remember(today, context) { hijriDateText(context, today) }

    Box(Modifier.fillMaxSize().background(backgroundBrush(background, uiState.nextPrayer?.key))) {
        if (background == "LAVALAMP") {
            // Always moving here, also when the rest of the app has a still background
            AppBackground(if (uiState.lavaMode == "FULL") "FULL" else "BALANCED", speed = 0.8f, alpha = 0.7f)
        }

        // The dhikr card and the notice at the top need room
        val hasDhikr = uiState.dhikr != null
        val hasNotice = uiState.notice != null
        val clockSize = if (!hasDhikr) 110.sp else if (!hasNotice) 92.sp else 60.sp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .burnInShift(now, shift.x, shift.y)
                .padding(start = 48.dp, top = if (hasNotice) 72.dp else 32.dp, end = 48.dp, bottom = bottomRoom),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Clock & Date Section
            Column(
                modifier = Modifier.weight(1.3f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                // Gets the height that the rest leaves. Newer Android versions draw Arabic lines
                // higher, and the dhikr card would otherwise lose its last line
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    val fitting = with(LocalDensity.current) { (maxHeight / CLOCK_LINE).toSp() }
                    val size = if (fitting < clockSize) fitting else clockSize
                    Text(
                        text = now.format(timeFormatter),
                        fontSize = size,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        lineHeight = size
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = now.format(dateFormatter),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.8f)
                )
                if (hijriDate != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hijriDate,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        color = Accent
                    )
                }
                Spacer(modifier = Modifier.height(if (hasDhikr) 16.dp else 32.dp))
                // Next Prayer countdown
                uiState.nextPrayer?.let { next ->
                    val displayName = LocaleUtils.getPrayerDisplayName(context, next.key)
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$displayName - ${uiState.timeLeft}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
                uiState.dhikr?.let {
                    Spacer(Modifier.height(16.dp))
                    DhikrCard(it, Modifier.padding(end = 28.dp))
                }
            }

            // Prayer List Section
            Column(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                uiState.prayers.forEach { prayer ->
                    PrayerRow(prayer, isNext = uiState.nextPrayer?.key == prayer.key)
                    if (prayer.key == "Fajr" && uiState.sunrise != null) {
                        SunriseRow(uiState.sunrise, Modifier.padding(horizontal = 6.dp))
                    }
                }
            }
        }

        TimesNoticeView(
            uiState,
            Modifier
                .align(Alignment.TopCenter)
                .padding(start = 58.dp, top = 16.dp, end = 58.dp)
                .burnInShift(now, shift.x, shift.y)
        )
    }
}

@Composable
private fun backgroundBrush(background: String?, nextPrayer: String?): Brush = remember(background, nextPrayer) {
    Brush.verticalGradient(
        if (background == "DYNAMIC") {
            when (nextPrayer) {
                "Fajr" -> listOf(Color(0xFF03001e), Color(0xFF7303c0), Color(0xFFec38bc)) // Twilight purple sunset
                "Dhuhr" -> listOf(Color(0xFF00c6ff), Color(0xFF0072ff)) // Sunny blue sky
                "Asr" -> listOf(Color(0xFFF27121), Color(0xFFE94057), Color(0xFF8A2387)) // Golden-purple sunset
                "Maghrib" -> listOf(Color(0xFFdb36a4), Color(0xFFf7ff00)) // Crimson orange sunset
                "Isha" -> listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)) // Starry sky
                else -> listOf(Night, Panel, Color(0xFF1B263B))
            }
        } else {
            listOf(Night, Color(0xFF070F18), Color(0xFF0B141E))
        }
    )
}

@Composable
private fun PrayerRow(prayer: PrayerTime, isNext: Boolean) {
    val context = LocalContext.current
    val displayName = LocaleUtils.getPrayerDisplayName(context, prayer.key)
    val cardBgColor = if (isNext) Accent.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f)
    val textColor = if (isNext) Accent else Color.White

    Surface(
        color = cardBgColor,
        shape = RoundedCornerShape(16.dp),
        border = if (isNext) BorderStroke(1.5.dp, Accent.copy(alpha = 0.8f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = displayName,
                fontSize = 20.sp,
                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                color = textColor
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = prayer.time,
                    fontSize = 18.sp,
                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                    color = textColor.copy(alpha = 0.9f)
                )
                if (isNext) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("🌙", fontSize = 18.sp)
                }
            }
        }
    }
}
