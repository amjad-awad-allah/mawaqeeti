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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.ui.home.HomeViewModel
import com.amjad.mawaqeeti.ui.components.*
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@Composable
fun DashboardScreen(
    onBack: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    KeepScreenOn()

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { interactions++; false }
            // Not focusable while the controls are open: the remote then belongs to them
            .then(if (showControls) Modifier else Modifier.initialFocus())
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !showControls) {
                showControls = true
            }
    ) {
        // The dhikr card must end above the hint at the bottom
        PrayerDisplay(
            uiState, now, bgMode, shift = DpOffset(10.dp, 8.dp),
            bottomRoom = if (uiState.dhikr != null) 72.dp else 32.dp
        )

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
