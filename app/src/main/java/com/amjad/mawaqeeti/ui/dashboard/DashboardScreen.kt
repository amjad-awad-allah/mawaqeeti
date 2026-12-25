package com.amjad.mawaqeeti.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.home.HomeViewModel
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.ui.theme.Panel
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.hijriDateText
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(
    onBack: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    KeepScreenOn()

    // Time & Date Updates
    val locale = Locale.getDefault()
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm:ss", locale) }
    val dateFormatter = remember { LocaleUtils.dateFormatter(locale) }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val currentTime = now.format(timeFormatter)
    val currentDate = now.format(dateFormatter)
    var currentHijriDate by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            currentHijriDate = hijriDateText(context, now.toLocalDate()).orEmpty()
            delay(1000)
        }
    }

    val bgMode by viewModel.displayBackground.collectAsState()

    // The OK button opens the controls
    var showControls by remember { mutableStateOf(false) }
    // Every key press restarts the wait, so the controls do not vanish while in use
    var interactions by remember { mutableIntStateOf(0) }
    LaunchedEffect(showControls, interactions) {
        if (showControls) {
            delay(8000)
            showControls = false
        }
    }

    // The first press opens the controls. While they are open, however long, the next one leaves
    BackHandler { if (showControls) onBack() else showControls = true }

    // Determine current background brush
    val backgroundBrush = remember(uiState.nextPrayer, bgMode) {
        if (bgMode == "DYNAMIC") {
            val nextKey = uiState.nextPrayer?.key
            val colors = when (nextKey) {
                "Fajr" -> listOf(Color(0xFF03001e), Color(0xFF7303c0), Color(0xFFec38bc)) // Twilight purple sunset
                "Dhuhr" -> listOf(Color(0xFF00c6ff), Color(0xFF0072ff)) // Sunny blue sky
                "Asr" -> listOf(Color(0xFFF27121), Color(0xFFE94057), Color(0xFF8A2387)) // Golden-purple sunset
                "Maghrib" -> listOf(Color(0xFFdb36a4), Color(0xFFf7ff00)) // Crimson orange sunset
                "Isha" -> listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)) // Starry sky
                else -> listOf(Night, Panel, Color(0xFF1B263B))
            }
            Brush.verticalGradient(colors)
        } else {
            Brush.verticalGradient(listOf(Night, Color(0xFF070F18), Color(0xFF0B141E)))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .onPreviewKeyEvent { interactions++; false }
            // Not focusable while the controls are open: the remote then belongs to them
            .then(if (showControls) Modifier else Modifier.initialFocus())
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !showControls) {
                showControls = true
            }
    ) {
        // Show Lavalamp if mode is selected
        if (bgMode == "LAVALAMP") {
            // Always moving here, also when the rest of the app has a still background
            AppBackground(if (uiState.lavaMode == "FULL") "FULL" else "BALANCED", speed = 0.8f, alpha = 0.7f)
        }

        // The dhikr card needs room, and must end above the hint at the bottom
        val hasDhikr = uiState.dhikr != null
        val clockSize = if (hasDhikr) 92.sp else 110.sp

        // Main Content
        Row(
            modifier = Modifier
                .fillMaxSize()
                .burnInShift(now, x = 10.dp, y = 8.dp)
                .padding(start = 48.dp, top = 32.dp, end = 48.dp, bottom = if (hasDhikr) 72.dp else 32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Clock & Date Section
            Column(
                modifier = Modifier.weight(1.3f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = currentTime,
                    fontSize = clockSize,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    lineHeight = clockSize
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = currentDate,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.8f)
                )
                if (currentHijriDate.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentHijriDate,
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
                    val isNext = uiState.nextPrayer?.key == prayer.key
                    DashboardPrayerRow(prayer = prayer, isNext = isNext)
                }
            }
        }

        TimesNoticeView(uiState, Modifier.align(Alignment.TopCenter).padding(start = 58.dp, top = 16.dp, end = 58.dp).burnInShift(now, x = 10.dp, y = 8.dp))

        // Says how to open the controls
        AnimatedVisibility(
            visible = !showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .burnInShift(now, x = 10.dp, y = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.dashboard_hint),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                    .padding(horizontal = 22.dp, vertical = 8.dp)
            )
        }

        // Overlay Toolbar Controls
        AnimatedVisibility(
            visible = showControls,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.95f),
                contentColor = Color.White,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconAction(
                        Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack,
                        Modifier.initialFocus()
                    )
                    bgMode?.let { mode ->
                        TextAction(
                            backgroundLabel(mode),
                            { interactions++; viewModel.nextDisplayBackground() },
                            icon = Icons.Default.Palette
                        )
                    }
                    TextAction(stringResource(R.string.close_dashboard), onBack, icon = Icons.Default.Close)
                }
            }
        }
    }
}

@Composable
private fun backgroundLabel(mode: String): String = stringResource(
    R.string.bg_mode_label,
    stringResource(
        when (mode) {
            "DYNAMIC" -> R.string.bg_mode_dynamic
            "LAVALAMP" -> R.string.bg_mode_lavalamp
            else -> R.string.bg_mode_dark
        }
    )
)

@Composable
fun DashboardPrayerRow(prayer: PrayerTime, isNext: Boolean) {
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
