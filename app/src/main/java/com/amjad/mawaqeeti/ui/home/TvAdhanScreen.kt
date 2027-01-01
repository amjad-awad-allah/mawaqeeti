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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.notification.AdhanService
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.util.LocaleUtils
import kotlinx.coroutines.delay

@Composable
fun TvAdhanScreen(
    prayerName: String,
    backgroundMode: String,
    /** Null when this prayer has no iqama countdown. */
    iqamaSecondsLeft: Long?,
    onClose: () -> Unit
) = AlertScreen(backgroundMode, speed = 0.8f, alpha = 1f, closeAfterMs = 5 * 60_000L, onClose) {
    Text(
        text = stringResource(R.string.adhan_time_now),
        color = Color.White.copy(alpha = 0.8f), fontSize = 32.sp
    )
    Text(
        text = LocaleUtils.getPrayerDisplayName(LocalContext.current, prayerName),
        color = Color.White, fontSize = 130.sp, lineHeight = 150.sp, fontWeight = FontWeight.Black
    )
    if (iqamaSecondsLeft != null) {
        Text(
            text = stringResource(R.string.iqama_countdown, minutesAndSeconds(iqamaSecondsLeft)),
            color = Accent, fontSize = 32.sp, fontWeight = FontWeight.Bold
        )
    }
}

/** Looks different from the adhan, with the word iqama as the biggest thing on the screen. */
@Composable
fun TvIqamaScreen(prayerName: String, backgroundMode: String, onClose: () -> Unit) =
    AlertScreen(backgroundMode, speed = 0.4f, alpha = 0.4f, closeAfterMs = 60_000L, onClose) {
        Text(
            text = stringResource(
                R.string.iqama_of, LocaleUtils.getPrayerDisplayName(LocalContext.current, prayerName)
            ),
            color = Accent, fontSize = 96.sp, lineHeight = 116.sp,
            fontWeight = FontWeight.Black, textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.iqama_desc),
            color = Color.White, fontSize = 32.sp, textAlign = TextAlign.Center
        )
    }

/**
 * Closes by itself after [closeAfterMs], because there may be nobody in the room. Closing also stops
 * the sound, so a longer recording of the user is heard to its end first.
 */
@Composable
internal fun AlertScreen(
    backgroundMode: String,
    speed: Float,
    alpha: Float,
    closeAfterMs: Long,
    onClose: () -> Unit,
    closeSize: Int = 24,
    padding: Dp = 48.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    LaunchedEffect(Unit) {
        delay(closeAfterMs)
        while (AdhanService.isPlaying) delay(1_000)
        onClose()
    }
    AppBackground(backgroundMode, speed, alpha)
    Column(
        modifier = Modifier.fillMaxSize().padding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        content()
        Spacer(modifier = Modifier.height(40.dp))
        TextAction(stringResource(R.string.close_alert), onClose, Modifier.initialFocus(), fontSize = closeSize)
    }
}
