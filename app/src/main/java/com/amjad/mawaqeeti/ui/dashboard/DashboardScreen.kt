package com.amjad.mawaqeeti.ui.dashboard

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.hijriDateText
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(
    isTv: Boolean,
    onBack: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current

    // Keep screen awake
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Time & Date Updates
    val locale = Locale.getDefault()
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm:ss", locale) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale) }

    var currentTime by remember { mutableStateOf(LocalDateTime.now().format(timeFormatter)) }
    var currentDate by remember { mutableStateOf(LocalDateTime.now().format(dateFormatter)) }
    var currentHijriDate by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            currentTime = now.format(timeFormatter)
            currentDate = now.format(dateFormatter)
            currentHijriDate = hijriDateText(context, now.toLocalDate()).orEmpty()
            delay(1000)
        }
    }

    // Background mode state: LAVALAMP, DYNAMIC, DARK
    var bgMode by rememberSaveable { mutableStateOf("LAVALAMP") }

    // Toggle controls visibility on screen tap
    var showControls by remember { mutableStateOf(false) }
    // Every key press or tap restarts the wait, so the controls do not vanish while in use
    var interactions by remember { mutableIntStateOf(0) }
    LaunchedEffect(showControls, interactions) {
        if (showControls) {
            delay(8000)
            showControls = false
        }
    }

    // Back opens or hides the controls. Only a second press right after the first one leaves
    var lastBack by remember { mutableStateOf<Long?>(null) }
    BackHandler {
        val now = SystemClock.uptimeMillis()
        if (lastBack?.let { now - it < DOUBLE_BACK_MS } == true) {
            onBack()
        } else {
            lastBack = now
            showControls = !showControls
        }
    }

    // Responsive configuration
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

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
                else -> listOf(Color(0xFF03070C), Color(0xFF0D1B2A), Color(0xFF1B263B))
            }
            Brush.verticalGradient(colors)
        } else {
            Brush.verticalGradient(listOf(Color(0xFF03070C), Color(0xFF070F18), Color(0xFF0B141E)))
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

        // Main Content
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 32.dp),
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
                        fontSize = 110.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        lineHeight = 110.sp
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
                            color = Color(0xFF64FFDA)
                        )
                    }
                    Spacer(modifier = Modifier.height(32.dp))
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
        } else {
            // Portrait layout - WRAPPED IN A SCROLLABLE COLUMN to prevent phone screens distortion
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(32.dp))
                // Clock & Date Section
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = currentTime,
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = currentDate,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    if (currentHijriDate.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentHijriDate,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF64FFDA)
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    // Next Prayer countdown
                    uiState.nextPrayer?.let { next ->
                        val displayName = LocaleUtils.getPrayerDisplayName(context, next.key)
                        Surface(
                            color = Color.White.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "$displayName - ${uiState.timeLeft}",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Prayer List Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.prayers.forEach { prayer ->
                        val isNext = uiState.nextPrayer?.key == prayer.key
                        DashboardPrayerRow(prayer = prayer, isNext = isNext)
                    }
                }
            }
        }

        TimesNoticeView(uiState, Modifier.align(Alignment.TopCenter).padding(top = 16.dp))

        // Tapping hint
        AnimatedVisibility(
            visible = !showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = stringResource(if (isTv) R.string.dashboard_hint_tv else R.string.dashboard_hint),
                color = Color.White,
                fontSize = if (isTv) 18.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                    .padding(horizontal = 22.dp, vertical = 8.dp)
            )
        }

        // Overlay Toolbar Controls - Responsive and TV remote-friendly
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
                if (isLandscape) {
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
                        TextAction(
                            backgroundLabel(bgMode),
                            { interactions++; bgMode = nextBackground(bgMode) },
                            icon = Icons.Default.Palette
                        )
                        TextAction(stringResource(R.string.close_dashboard), onBack, icon = Icons.Default.Close)
                    }
                } else {
                    // Mobile Portrait Stacked/Compact Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconAction(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
                            Text(
                                text = stringResource(R.string.dashboard_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            IconAction(Icons.Default.Close, stringResource(R.string.close_dashboard), onBack)
                        }

                        ActionRow(
                            backgroundLabel(bgMode),
                            { interactions++; bgMode = nextBackground(bgMode) },
                            leading = { Icon(Icons.Default.Palette, null) }
                        )
                    }
                }
            }
        }
    }
}

private const val DOUBLE_BACK_MS = 2000L

private fun nextBackground(mode: String) = when (mode) {
    "DYNAMIC" -> "LAVALAMP"
    "LAVALAMP" -> "DARK"
    else -> "DYNAMIC"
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
    val cardBgColor = if (isNext) Color(0xFF64FFDA).copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f)
    val textColor = if (isNext) Color(0xFF64FFDA) else Color.White

    Surface(
        color = cardBgColor,
        shape = RoundedCornerShape(16.dp),
        border = if (isNext) BorderStroke(1.5.dp, Color(0xFF64FFDA).copy(alpha = 0.8f)) else null,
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
                if (prayer.isPrayed) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("✅", fontSize = 18.sp)
                } else if (isNext) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("🌙", fontSize = 18.sp)
                }
            }
        }
    }
}
