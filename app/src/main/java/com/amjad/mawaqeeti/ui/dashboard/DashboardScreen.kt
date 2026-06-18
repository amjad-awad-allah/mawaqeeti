package com.amjad.mawaqeeti.ui.dashboard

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.home.HomeViewModel
import com.amjad.mawaqeeti.util.LocaleUtils
import com.example.lavalamp.LavaContainerMode
import com.example.lavalamp.LavaLamp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(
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
    val hijriFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", locale) }

    var currentTime by remember { mutableStateOf(LocalDateTime.now().format(timeFormatter)) }
    var currentDate by remember { mutableStateOf(LocalDateTime.now().format(dateFormatter)) }
    var currentHijriDate by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            currentTime = now.format(timeFormatter)
            currentDate = now.format(dateFormatter)
            currentHijriDate = try {
                val hijri = HijrahDate.now()
                hijri.format(hijriFormatter)
            } catch (e: Exception) {
                ""
            }
            delay(1000)
        }
    }

    // Background mode state: DYNAMIC, LAVALAMP, DARK
    var bgMode by remember { mutableStateOf("DYNAMIC") }

    // Toggle controls visibility on screen tap
    var showControls by remember { mutableStateOf(false) }
    LaunchedEffect(showControls) {
        if (showControls) {
            delay(5000) // Keep visible for 5s
            showControls = false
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
            .clickable { showControls = !showControls }
    ) {
        // Show Lavalamp if mode is selected
        if (bgMode == "LAVALAMP") {
            LavaLamp(
                containerMode = LavaContainerMode.AMBIENT_BACKGROUND,
                modifier = Modifier.fillMaxSize().alpha(0.35f),
                speed = 0.3f
            )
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
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.prayers.forEach { prayer ->
                        val isNext = uiState.nextPrayer?.key == prayer.key
                        DashboardPrayerRow(prayer = prayer, isNext = isNext)
                    }
                }
            }
        }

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
                text = stringResource(R.string.dashboard_hint),
                color = Color.White.copy(alpha = 0.3f),
                fontSize = 12.sp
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
                color = Color.Black.copy(alpha = 0.85f),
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
                        val backInteraction = remember { MutableInteractionSource() }
                        val backFocused by backInteraction.collectIsFocusedAsState()
                        IconButton(
                            onClick = onBack,
                            interactionSource = backInteraction,
                            modifier = Modifier
                                .border(
                                    width = if (backFocused) 2.dp else 0.dp,
                                    color = if (backFocused) Color(0xFF64FFDA) else Color.Transparent,
                                    shape = CircleShape
                                )
                                .background(
                                    color = if (backFocused) Color.White.copy(alpha = 0.1f) else Color.Transparent,
                                    shape = CircleShape
                                )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.bg_mode_label,
                                    when (bgMode) {
                                        "DYNAMIC" -> stringResource(R.string.bg_mode_dynamic)
                                        "LAVALAMP" -> stringResource(R.string.bg_mode_lavalamp)
                                        else -> "Dark"
                                    }
                                ),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64FFDA)
                            )
                            
                            val paletteInteraction = remember { MutableInteractionSource() }
                            val paletteFocused by paletteInteraction.collectIsFocusedAsState()
                            IconButton(
                                onClick = {
                                    bgMode = when (bgMode) {
                                        "DYNAMIC" -> "LAVALAMP"
                                        "LAVALAMP" -> "DARK"
                                        else -> "DYNAMIC"
                                    }
                                },
                                interactionSource = paletteInteraction,
                                modifier = Modifier
                                    .border(
                                        width = if (paletteFocused) 2.dp else 0.dp,
                                        color = if (paletteFocused) Color(0xFF64FFDA) else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .background(
                                        color = if (paletteFocused) Color.White.copy(alpha = 0.1f) else Color.Transparent,
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(Icons.Default.Palette, null, tint = Color.White)
                            }
                        }

                        val closeInteraction = remember { MutableInteractionSource() }
                        val closeFocused by closeInteraction.collectIsFocusedAsState()
                        TextButton(
                            onClick = onBack,
                            interactionSource = closeInteraction,
                            modifier = Modifier
                                .border(
                                    width = if (closeFocused) 2.dp else 0.dp,
                                    color = if (closeFocused) Color(0xFF64FFDA) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(
                                    color = if (closeFocused) Color.White.copy(alpha = 0.1f) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Icon(Icons.Default.Close, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.close_dashboard), color = Color.White)
                        }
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
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
                            }
                            Text(
                                text = stringResource(R.string.dashboard_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            IconButton(onClick = onBack) {
                                Icon(Icons.Default.Close, null, tint = Color.White)
                            }
                        }

                        // Compact Selector Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    bgMode = when (bgMode) {
                                        "DYNAMIC" -> "LAVALAMP"
                                        "LAVALAMP" -> "DARK"
                                        else -> "DYNAMIC"
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Palette, null, tint = Color(0xFF64FFDA), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.bg_mode_label,
                                        when (bgMode) {
                                            "DYNAMIC" -> stringResource(R.string.bg_mode_dynamic)
                                            "LAVALAMP" -> stringResource(R.string.bg_mode_lavalamp)
                                            else -> "Dark"
                                        }
                                    ),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "🔄",
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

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
