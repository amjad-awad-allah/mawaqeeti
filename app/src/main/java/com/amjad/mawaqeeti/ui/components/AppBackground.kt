package com.amjad.mawaqeeti.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.lavalamp.LavaContainerMode
import com.example.lavalamp.LavaLamp

/**
 * The liquid background, or a still one in battery saver mode. The still one is drawn once,
 * so it costs weak TVs nothing. That mode is the default on devices with little memory.
 */
@Composable
fun AppBackground(mode: String, speed: Float, alpha: Float = 1f) {
    if (mode == "BATTERY_SAVER") {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Color(0xFF0B3B3A), Color(0xFF071522), Night))
            )
        )
    } else {
        Box(Modifier.fillMaxSize().background(Night)) {
            LavaLamp(
                modifier = Modifier.fillMaxSize().alpha(alpha),
                containerMode = LavaContainerMode.AMBIENT_BACKGROUND,
                speed = if (mode == "FULL") speed * 1.5f else speed
            )
        }
    }
}
