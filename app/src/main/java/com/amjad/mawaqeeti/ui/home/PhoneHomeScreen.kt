package com.amjad.mawaqeeti.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.hijriDateText
import java.time.LocalDate

/** The home screen of phones and tablets: one column that scrolls. */
@Composable
fun PhoneHomeScreen(
    onSettingsClick: () -> Unit,
    onCityClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    PhoneHomeContent(uiState, LocalDate.now(), onSettingsClick, onCityClick)
}

@Composable
fun PhoneHomeContent(uiState: HomeUiState, today: LocalDate, onSettingsClick: () -> Unit, onCityClick: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.TopCenter) {
        AppBackground(uiState.lavaMode, speed = 0.8f, alpha = 0.45f)
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .wrapContentWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextAction(uiState.cityName, onCityClick, icon = Icons.Default.LocationOn)
                }
                IconAction(Icons.Default.Settings, stringResource(R.string.settings_title), onSettingsClick)
            }
            NextPrayerCard(uiState, today)
            TimesNoticeView(uiState, Modifier.fillMaxWidth())
            if (uiState.prayers.isNotEmpty()) Column(
                Modifier.fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.today_prayers), Modifier.padding(horizontal = 6.dp),
                    color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                uiState.prayers.forEach { prayer ->
                    PhonePrayerRow(prayer, isNext = uiState.nextPrayer?.key == prayer.key)
                    if (prayer.key == "Fajr" && uiState.sunrise != null) SunriseRow(uiState.sunrise)
                }
            }
            // Last, because its height changes with the text
            uiState.dhikr?.let { DhikrCard(it, grows = true) }
        }
    }
}

@Composable
private fun NextPrayerCard(uiState: HomeUiState, today: LocalDate) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(today, locale) { today.format(LocaleUtils.dateFormatter(locale)) }
    val hijriDate = remember(today, context) { hijriDateText(context, today) }
    Column(
        Modifier.fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(date, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp, textAlign = TextAlign.Center)
        if (hijriDate != null) Text(hijriDate, color = Accent, fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        val next = uiState.nextPrayer
        Text(
            if (next != null) {
                stringResource(R.string.next_prayer_label, LocaleUtils.getPrayerDisplayName(context, next.key))
            } else stringResource(if (uiState.notice == null) R.string.loading else R.string.no_times),
            color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        if (next != null) {
            Text(
                uiState.timeLeft, color = Color.White, fontSize = 60.sp, lineHeight = 70.sp,
                fontWeight = FontWeight.Black, maxLines = 1
            )
            Text(
                stringResource(R.string.time_left_to_adhan), color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp
            )
        }
        IqamaView(uiState, Modifier.padding(top = 10.dp), fontSize = 18, align = TextAlign.Center)
        RamadanView(uiState, Modifier.padding(top = 10.dp), fontSize = 16, align = TextAlign.Center)
    }
}

@Composable
private fun PhonePrayerRow(prayer: PrayerTime, isNext: Boolean) {
    val color = if (isNext) Accent else Color.White
    val weight = if (isNext) FontWeight.Bold else FontWeight.Medium
    Row(
        Modifier.fillMaxWidth()
            .background(
                if (isNext) Accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 18.dp, vertical = 13.dp)
    ) {
        Text(
            LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer.key),
            Modifier.weight(1f), color = color, fontSize = 18.sp, fontWeight = weight
        )
        Text(prayer.time, color = color, fontSize = 18.sp, fontWeight = weight)
    }
}

/** The adhan or the iqama on a phone. It opens over the lock screen, or from the notification. */
@Composable
fun PhoneAdhanScreen(
    prayerName: String,
    isIqama: Boolean,
    backgroundMode: String,
    /** Null when this prayer has no iqama countdown. */
    iqamaSecondsLeft: Long?,
    onClose: () -> Unit
) = AlertScreen(
    // Closes soon after the sound, to save the battery
    backgroundMode, speed = 0.6f, alpha = 0.6f, closeAfterMs = 60_000L, onClose, closeSize = 20, padding = 24.dp
) {
    val name = LocaleUtils.getPrayerDisplayName(LocalContext.current, prayerName)
    Text(
        stringResource(if (isIqama) R.string.iqama_desc else R.string.adhan_time_now),
        color = Color.White.copy(alpha = 0.85f), fontSize = 22.sp, textAlign = TextAlign.Center
    )
    Text(
        if (isIqama) stringResource(R.string.iqama_of, name) else name,
        color = if (isIqama) Accent else Color.White, fontSize = if (isIqama) 44.sp else 60.sp,
        lineHeight = if (isIqama) 58.sp else 76.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
    )
    if (!isIqama && iqamaSecondsLeft != null) {
        Text(
            stringResource(R.string.iqama_countdown, minutesAndSeconds(iqamaSecondsLeft)),
            color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
    }
}
