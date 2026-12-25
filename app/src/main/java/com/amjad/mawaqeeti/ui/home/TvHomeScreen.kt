package com.amjad.mawaqeeti.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.util.LocaleUtils

@Composable
fun TvHomeScreen(
    onSettingsClick: () -> Unit,
    onCityClick: () -> Unit,
    onDashboardClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    TvHomeContent(uiState, onSettingsClick, onCityClick, onDashboardClick)
}

@Composable
fun TvHomeContent(
    uiState: HomeUiState,
    onSettingsClick: () -> Unit,
    onCityClick: () -> Unit,
    onDashboardClick: () -> Unit
) {
    AppBackground(uiState.lavaMode, speed = 0.9f, alpha = 0.8f)

    // Coming back from another screen lands on the button that opened it
    var lastOpened by rememberSaveable { mutableIntStateOf(0) }

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        Column(Modifier.weight(1.5f).fillMaxHeight()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextAction(
                    stringResource(R.string.dashboard_short), { lastOpened = 0; onDashboardClick() },
                    if (lastOpened == 0) Modifier.initialFocus() else Modifier, icon = Icons.Default.Tv
                )
                TextAction(
                    uiState.cityName, { lastOpened = 1; onCityClick() },
                    Modifier.weight(1f, fill = false).then(if (lastOpened == 1) Modifier.initialFocus() else Modifier),
                    icon = Icons.Default.LocationOn
                )
                TextAction(
                    stringResource(R.string.settings_title), { lastOpened = 2; onSettingsClick() },
                    if (lastOpened == 2) Modifier.initialFocus() else Modifier, icon = Icons.Default.Settings
                )
            }

            Spacer(Modifier.weight(1f))
            Text(
                text = uiState.nextPrayer?.let {
                    stringResource(
                        R.string.next_prayer_label,
                        LocaleUtils.getPrayerDisplayName(LocalContext.current, it.key)
                    )
                } ?: stringResource(if (uiState.notice == null) R.string.loading else R.string.no_times),
                color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold
            )
            if (uiState.nextPrayer != null) {
                // With a dhikr and a notice below it there is no room for the big one
                val isCrowded = uiState.dhikr != null && uiState.notice != null
                Text(
                    uiState.timeLeft, color = Color.White, fontSize = if (isCrowded) 44.sp else 96.sp,
                    fontWeight = FontWeight.Black, lineHeight = if (isCrowded) 48.sp else 108.sp
                )
                Text(
                    stringResource(R.string.time_left_to_adhan),
                    color = Color.White.copy(alpha = 0.7f), fontSize = 20.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            IqamaView(uiState, fontSize = 24)
            RamadanView(uiState, fontSize = 20)
            Spacer(Modifier.weight(1f))
            uiState.dhikr?.let { DhikrCard(it) }
            if (uiState.notice != null) {
                Spacer(Modifier.height(8.dp))
                TimesNoticeView(uiState)
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.today_prayers),
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
            uiState.prayers.forEach { prayer ->
                TvPrayerItem(prayer, isNext = uiState.nextPrayer?.key == prayer.key, Modifier.weight(1f))
                if (prayer.key == "Fajr" && uiState.sunrise != null) SunriseRow(uiState.sunrise)
            }
        }
    }
}

@Composable
private fun TvPrayerItem(prayer: PrayerTime, isNext: Boolean, modifier: Modifier) {
    val color = if (isNext) Accent else Color.White
    val weight = if (isNext) FontWeight.Bold else FontWeight.Medium
    Row(
        modifier
            .fillMaxWidth()
            .background(
                if (isNext) Accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f),
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer.key),
            Modifier.weight(1f), color = color, fontSize = 22.sp, fontWeight = weight
        )
        Text(prayer.time, color = color, fontSize = 22.sp, fontWeight = weight)
    }
}

/** Not a prayer, so it is smaller and never counts as the next one. */
@Composable
fun SunriseRow(time: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        Text(stringResource(R.string.sunrise), Modifier.weight(1f), color = Color(0xFFFFE3A0), fontSize = 16.sp)
        Text(time, color = Color(0xFFFFE3A0), fontSize = 16.sp)
    }
}
