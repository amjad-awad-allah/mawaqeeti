package com.amjad.mawaqeeti.ui.home

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.res.stringResource
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.util.LocaleUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onSettingsClick: () -> Unit,
    onCityClick: () -> Unit,
    onDashboardClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is HomeViewModel.HomeEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }
    
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF03070C))) {
        AppBackground(uiState.lavaMode, speed = 0.4f, alpha = 0.3f)

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    },
                    actions = {
                        IconAction(Icons.Default.Tv, stringResource(R.string.dashboard_short), onDashboardClick)
                        IconAction(Icons.Default.Settings, stringResource(R.string.settings_title), onSettingsClick)
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TextAction(uiState.cityName, onCityClick, icon = Icons.Default.LocationOn)
                TimesNoticeView(uiState, Modifier.padding(top = 8.dp))

                // The Master Liquid Card with Obstacle Deflection
                Box(modifier = Modifier.padding(vertical = 16.dp)) {
                    LiquidCountdownCard(uiState)
                }
                IqamaView(uiState)
                RamadanView(uiState)
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Prayer List Headers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.daily_prayers), style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.today), color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(16.dp))
                
                uiState.prayers.forEach { prayer ->
                    val displayName = LocaleUtils.getPrayerDisplayName(
                        context = androidx.compose.ui.platform.LocalContext.current,
                        englishKey = prayer.key
                    )
                    ModernLiquidPrayerItem(
                        prayer = prayer.copy(key = displayName),
                        isNext = uiState.nextPrayer?.key == prayer.key,
                        onPrayed = { viewModel.togglePrayer(prayer.key, !prayer.isPrayed) }
                    )
                    if (prayer.key == "Fajr") uiState.sunrise?.let { SunriseRow(it) }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                
                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        if (uiState.showCompletionOverlay) {
            CompletionOverlay(uiState.lavaMode, onDismiss = { viewModel.dismissCompletionOverlay() })
        }
    }
}

@Composable
fun LiquidCountdownCard(uiState: HomeUiState) {
    val progressColors = getColorsForProgress(uiState.progressCount)
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(40.dp))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(40.dp))
    ) {
        AppBackground(uiState.lavaMode, speed = 0.6f)

        // Glassy Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f))
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = uiState.nextPrayer?.let {
                        // Translate English key → localized display name in UI layer only
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        val displayName = LocaleUtils.getPrayerDisplayName(ctx, it.key)
                        stringResource(R.string.next_prayer_label, displayName)
                    } ?: stringResource(if (uiState.notice == null) R.string.loading else R.string.no_times),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = if (uiState.nextPrayer != null) uiState.timeLeft else "--:--",
                style = TextStyle(
                    fontWeight = FontWeight.Black,
                    fontSize = 72.sp,
                    letterSpacing = (-2).sp
                ),
                color = Color.White
            )
        }
    }
}

// QuickStatsSection and StatCard removed temporarily as requested

@Composable
fun ModernLiquidPrayerItem(prayer: PrayerTime, isNext: Boolean, onPrayed: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val cardAlpha = if (prayer.isPrayed) 0.4f else 1f
    val accentColor = if (isNext) Color(0xFF64FFDA) else Color.White
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(when {
                focused -> Accent.copy(alpha = 0.3f)
                isNext -> Color.White.copy(alpha = 0.05f)
                else -> Color.Transparent
            })
            .border(3.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(24.dp))
            .clickable(interactionSource, LocalIndication.current) { onPrayed() }
            .alpha(cardAlpha)
    ) {
        // If it's the next prayer, add a subtle liquid pulse at the side
        if (isNext) {
            Box(modifier = Modifier.fillMaxHeight().width(6.dp).background(Color(0xFF64FFDA), RoundedCornerShape(bottomStart = 24.dp, topStart = 24.dp)))
        }

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    color = if (prayer.isPrayed) Color(0xFF64FFDA).copy(alpha = 0.2f) else accentColor.copy(alpha = 0.1f),
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (prayer.isPrayed) {
                            Icon(Icons.Default.Done, null, tint = Color(0xFF64FFDA), modifier = Modifier.size(20.dp))
                        } else {
                            Text(prayer.key.removePrefix("ال").take(1), color = accentColor, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(prayer.key, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal)
                    Text(prayer.time, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
                }
            }
            
            if (isNext && !prayer.isPrayed) {
                Surface(
                    color = Color(0xFF64FFDA).copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.now_badge), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = Color(0xFF64FFDA), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

fun getColorsForProgress(count: Int): List<Color> {
    return when {
        count < 2 -> listOf(Color(0xFF0D47A1), Color(0xFF42A5F5)) // Blue deep
        count < 4 -> listOf(Color(0xFF4A148C), Color(0xFFAB47BC)) // Purple deep
        count < 5 -> listOf(Color(0xFFE65100), Color(0xFFFFB74D)) // Orange deep
        else -> listOf(Color(0xFF1B5E20), Color(0xFF66BB6A)) // Green success
    }
}

@Composable
fun CompletionOverlay(mode: String, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(240.dp).clip(CircleShape)) {
                AppBackground(mode, speed = 1f)
                Icon(
                    Icons.Default.EmojiEvents, 
                    null, 
                    tint = Color.White, 
                    modifier = Modifier.size(100.dp).align(Alignment.Center)
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.mashallah), style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.all_prayers_done), color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.height(40.dp))
            TextAction(stringResource(R.string.alhamdulillah), onDismiss, Modifier.initialFocus(), fontSize = 18)
        }
    }
}
