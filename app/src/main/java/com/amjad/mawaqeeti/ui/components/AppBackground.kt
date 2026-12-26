package com.amjad.mawaqeeti.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.DeviceUtils
import io.github.amjad_awad_allah.lavalamp.LavaAppearance
import io.github.amjad_awad_allah.lavalamp.LavaLamp
import io.github.amjad_awad_allah.lavalamp.LavaMode
import io.github.amjad_awad_allah.lavalamp.LavaQuality
import io.github.amjad_awad_allah.lavalamp.LavaViscosity

/**
 * The liquid background, or a still one in battery saver mode. The still one is drawn once,
 * so it costs weak TVs nothing. On devices with little memory the lamp has less to draw.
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
            val context = LocalContext.current
            val weak = remember { DeviceUtils.isWeak(context) }
            val calmSpeed = speed.coerceAtMost(LAMP_MAX_SPEED) * LAMP_SPEED_FACTOR
            LavaLamp(
                modifier = Modifier.fillMaxSize().alpha(alpha),
                blobCount = if (weak) 16 else 22,
                blobScale = if (weak) 2.4f else 2.1f,
                speed = if (mode == "FULL") calmSpeed * 1.5f else calmSpeed,
                sensorReactive = false,
                mode = lampColors,
                // The blobs are twice the library's size, so they need its widest melting
                appearance = LavaAppearance(viscosity = LavaViscosity.THICK_HONEY),
                // Both draw at half the resolution. LOW also leaves out the light, at 30 frames a second
                quality = if (weak) LavaQuality.LOW else LavaQuality.MEDIUM
            )
        }
    }
}

private val lampColors = LavaMode.Vector(
    customColors = listOf(
        Color(0xFF00C2A8), // turquoise
        Color(0xFF2563EB), // blue
        Color(0xFF7C3AED), // violet
        Color(0xFFDB2777), // rose
        Color(0xFFE08A1E)  // amber
    )
)

private const val LAMP_MAX_SPEED = 0.45f

/** Large blobs on a TV need a higher speed than the library's own to rise at the same calm pace. */
private const val LAMP_SPEED_FACTOR = 2.9f
