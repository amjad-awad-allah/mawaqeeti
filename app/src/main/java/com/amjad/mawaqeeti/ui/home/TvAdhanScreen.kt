package com.amjad.mawaqeeti.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.util.LocaleUtils

@Composable
fun TvAdhanScreen(
    prayerName: String,
    backgroundMode: String,
    /** Null when this prayer has no iqama countdown. */
    iqamaSecondsLeft: Long?,
    onClose: () -> Unit
) {
    val context = LocalContext.current

    // Auto-close the adhan screen after 5 minutes.
    // This prevents the TV from staying on the adhan screen indefinitely
    // when no user is present to dismiss it manually.
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(5 * 60 * 1000L)
        onClose()
    }

    AppBackground(backgroundMode, speed = 0.8f)

    Column(
        modifier = Modifier.fillMaxSize().padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.adhan_time_now),
            color = Color.White.copy(alpha = 0.8f), fontSize = 32.sp
        )
        Text(
            text = LocaleUtils.getPrayerDisplayName(context, prayerName),
            color = Color.White, fontSize = 130.sp, lineHeight = 150.sp, fontWeight = FontWeight.Black
        )
        if (iqamaSecondsLeft != null) {
            Text(
                text = stringResource(R.string.iqama_countdown, minutesAndSeconds(iqamaSecondsLeft)),
                color = Accent, fontSize = 32.sp, fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(40.dp))
        TextAction(stringResource(R.string.close_alert), onClose, Modifier.initialFocus(), fontSize = 24)
    }
}

/** Laid out differently from the adhan, with the word iqama as the biggest thing on the screen. */
@Composable
fun TvIqamaScreen(prayerName: String, backgroundMode: String, onClose: () -> Unit) {
    val prayer = LocaleUtils.getPrayerDisplayName(LocalContext.current, prayerName)

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60 * 1000L)
        onClose()
    }

    AppBackground(backgroundMode, speed = 0.4f, alpha = 0.4f)

    Column(
        modifier = Modifier.fillMaxSize().padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.iqama_of, prayer),
            color = Accent, fontSize = 96.sp, lineHeight = 116.sp,
            fontWeight = FontWeight.Black, textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.iqama_desc),
            color = Color.White, fontSize = 32.sp, textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(40.dp))
        TextAction(stringResource(R.string.close_alert), onClose, Modifier.initialFocus(), fontSize = 24)
    }
}
