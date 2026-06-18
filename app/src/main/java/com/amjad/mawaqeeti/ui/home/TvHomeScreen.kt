package com.amjad.mawaqeeti.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.*
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.example.lavalamp.LavaContainerMode
import com.example.lavalamp.LavaLamp
import androidx.compose.foundation.BorderStroke

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvHomeScreen(
    onSettingsClick: () -> Unit,
    onTestClick: () -> Unit,
    onDashboardClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF03070C))) {
        // Full screen ambient liquid
        LavaLamp(
            modifier = Modifier.fillMaxSize(),
            containerMode = LavaContainerMode.AMBIENT_BACKGROUND,
            speed = 0.5f
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Side: Next Prayer & Countdown
            Column(
                modifier = Modifier.weight(1.5f),
                horizontalAlignment = Alignment.Start
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                    
                    Spacer(modifier = Modifier.width(32.dp))
                    
                    // Dashboard Button for TV
                    Surface(
                        onClick = onDashboardClick,
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color(0xFF64FFDA).copy(alpha = 0.1f),
                            focusedContainerColor = Color(0xFF64FFDA),
                            contentColor = Color.White,
                            focusedContentColor = Color(0xFF03070C)
                        ),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, Color(0xFF64FFDA)),
                                shape = RoundedCornerShape(12.dp)
                            )
                        )
                    ) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.dashboard_button),
                                color = LocalContentColor.current,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Settings Button for TV
                    Surface(
                        onClick = onSettingsClick,
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color.White.copy(alpha = 0.05f),
                            focusedContainerColor = Color(0xFF64FFDA),
                            contentColor = Color.White,
                            focusedContentColor = Color(0xFF03070C)
                        ),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, Color(0xFF64FFDA)),
                                shape = RoundedCornerShape(12.dp)
                            )
                        )
                    ) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.settings_title) + " ⚙️",
                                color = LocalContentColor.current,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Test Lab Button for TV
                    Surface(
                        onClick = onTestClick,
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color(0xFF64FFDA).copy(alpha = 0.1f),
                            focusedContainerColor = Color(0xFF64FFDA),
                            contentColor = Color.White,
                            focusedContentColor = Color(0xFF03070C)
                        ),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, Color(0xFF64FFDA)),
                                shape = RoundedCornerShape(12.dp)
                            )
                        )
                    ) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.test_lab_title),
                                color = LocalContentColor.current,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Surface(
                    colors = SurfaceDefaults.colors(
                        containerColor = Color.White.copy(alpha = 0.1f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = uiState.nextPrayer?.let {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            val displayName = com.amjad.mawaqeeti.util.LocaleUtils.getPrayerDisplayName(ctx, it.key)
                            stringResource(R.string.next_prayer_label, displayName)
                        } ?: stringResource(R.string.loading),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = uiState.timeLeft,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 120.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = Color.White
                )
                
                Text(
                    text = stringResource(R.string.time_left_to_adhan),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }

            // Right Side: Prayer List
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(32.dp)),
                colors = SurfaceDefaults.colors(containerColor = Color.Black.copy(alpha = 0.4f))
            ) {
                LazyColumn(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.today_prayers),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    items(uiState.prayers) { prayer ->
                        TvPrayerItem(
                            prayer = prayer,
                            isNext = uiState.nextPrayer?.key == prayer.key
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvPrayerItem(prayer: PrayerTime, isNext: Boolean) {
    val backgroundColor = if (isNext) Color(0xFF64FFDA).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f)

    Surface(
        onClick = {},
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = backgroundColor,
            focusedContainerColor = Color(0xFF64FFDA),
            contentColor = Color.White,
            focusedContentColor = Color(0xFF03070C)
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color(0xFF64FFDA)),
                shape = RoundedCornerShape(16.dp)
            )
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = com.amjad.mawaqeeti.util.LocaleUtils.getPrayerDisplayName(
                        androidx.compose.ui.platform.LocalContext.current,
                        prayer.key
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = LocalContentColor.current,
                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    text = prayer.time,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LocalContentColor.current.copy(alpha = 0.6f)
                )
            }
            
            if (prayer.isPrayed) {
                Text("✅", fontSize = 24.sp)
            } else if (isNext) {
                Text("🌙", fontSize = 24.sp, color = if (LocalContentColor.current == Color(0xFF03070C)) Color(0xFF03070C) else Color(0xFF64FFDA))
            }
        }
    }
}
