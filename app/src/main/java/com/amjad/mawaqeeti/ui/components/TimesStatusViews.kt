package com.amjad.mawaqeeti.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.ui.home.HomeUiState
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.TimesNotice
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** When the times were last fetched, in words. Null if this was never stored. */
@Composable
fun lastUpdateText(lastFetchAt: Long?): String? {
    if (lastFetchAt == null) return null
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val time = Instant.ofEpochMilli(lastFetchAt).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEEE d MMMM · HH:mm", locale))
    return stringResource(R.string.last_update, time)
}

@Composable
private fun dayText(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("d MMMM", LocalConfiguration.current.locales[0] ?: Locale.getDefault()))

/** Says whether the internet is missing, what that means for the times, and when they were last fetched. */
@Composable
fun TimesNoticeView(state: HomeUiState, modifier: Modifier = Modifier) {
    val notice = state.notice ?: return
    val meaning = when (notice) {
        TimesNotice.NO_DATA -> stringResource(R.string.notice_no_data)
        TimesNotice.WRONG_CLOCK -> stringResource(R.string.notice_wrong_clock)
        TimesNotice.OTHER_CITY -> stringResource(R.string.notice_other_city, state.timesCity.orEmpty(), state.cityName)
        TimesNotice.OTHER_CHOICE -> stringResource(R.string.notice_other_choice)
        TimesNotice.CLOCKS_CHANGED -> stringResource(R.string.notice_clocks_changed)
        TimesNotice.VERY_OLD -> stringResource(R.string.notice_very_old)
        TimesNotice.OLD -> stringResource(R.string.notice_old)
        TimesNotice.TIME_ZONE -> stringResource(R.string.notice_time_zone, state.cityName)
        TimesNotice.NO_SUNRISE -> stringResource(R.string.notice_no_sunrise, state.cityName)
        TimesNotice.OFFLINE -> state.rightUntil?.let { stringResource(R.string.notice_offline_until, dayText(it)) }
            ?: stringResource(R.string.notice_offline)
    }
    // The internet does not help with these two
    val isFetched = notice == TimesNotice.TIME_ZONE || notice == TimesNotice.NO_SUNRISE
    val title = when {
        isFetched -> null
        state.online -> stringResource(R.string.notice_title_not_updated)
        else -> stringResource(R.string.notice_title_offline)
    }
    Row(
        modifier
            .background(Color(0xFF4A3500), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (title == null || state.online) Icons.Default.Warning else Icons.Default.CloudOff,
            null, Modifier.size(22.dp), tint = Color(0xFFFFD166)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            if (title != null) {
                Text(
                    listOfNotNull(title, lastUpdateText(state.lastFetchAt)).joinToString(" · "),
                    color = Color(0xFFFFE3A0), fontSize = 13.sp, lineHeight = 17.sp
                )
            }
            Text(meaning, color = Color.White, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** The iqama countdown, while there is one. */
@Composable
fun IqamaView(state: HomeUiState, modifier: Modifier = Modifier, fontSize: Int = 20, align: TextAlign? = null) {
    val iqama = state.iqama ?: return
    val prayer = LocaleUtils.getPrayerDisplayName(LocalContext.current, iqama.prayerKey)
    Text(
        stringResource(R.string.iqama_in, prayer, minutesAndSeconds(iqama.secondsLeft)),
        modifier, color = Accent, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, textAlign = align
    )
}

@Composable
fun RamadanView(state: HomeUiState, modifier: Modifier = Modifier, fontSize: Int = 18, align: TextAlign? = null) {
    val times = state.ramadan ?: return
    Text(
        stringResource(R.string.ramadan_times, times.imsak, times.iftar),
        modifier, color = Color(0xFFFFE3A0), fontSize = fontSize.sp, fontWeight = FontWeight.Bold, textAlign = align
    )
}

fun minutesAndSeconds(seconds: Long): String =
    String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
