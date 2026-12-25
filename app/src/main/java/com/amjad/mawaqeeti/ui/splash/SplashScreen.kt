package com.amjad.mawaqeeti.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.ui.components.AppBackground
import kotlinx.coroutines.delay
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night

@Composable
fun SplashScreen(
    onInitializationComplete: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val isReady by viewModel.isReady.collectAsState()
    val backgroundMode by viewModel.backgroundMode.collectAsState()

    val transitionState = remember { MutableTransitionState(false) }.apply { targetState = true }
    val transition = rememberTransition(transitionState, label = "SplashTransition")
    
    val scale by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow) },
        label = "Scale"
    ) { if (it) 1f else 0.8f }
    
    val alpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 1500) },
        label = "Alpha"
    ) { if (it) 1f else 0f }

    LaunchedEffect(isReady) {
        if (isReady) {
            // Keep the eye-candy for a bit longer if initialization was too fast
            delay(1200)
            onInitializationComplete()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Night)) {
        AppBackground(backgroundMode, speed = 0.3f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .scale(scale)
                .alpha(alpha),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Adhan TV",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp
                ),
                color = Color.White
            )
            Text(
                text = "أذان التلفاز",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Light,
                    letterSpacing = 2.sp
                ),
                color = Accent.copy(alpha = 0.8f)
            )
            
            Spacer(modifier = Modifier.height(48.dp))
            
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Accent,
                strokeWidth = 2.dp
            )
        }
    }
}
