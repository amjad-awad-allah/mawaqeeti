package com.amjad.mawaqeeti.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.DeviceUtils
import com.example.lavalamp.LavaContainerMode
import com.example.lavalamp.LavaLamp
import com.example.lavalamp.LavaMode
import com.example.lavalamp.LavaPhysicsConfig
import com.example.lavalamp.LavaShaderConfig
import kotlin.math.ceil
import kotlin.math.roundToInt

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
            LavaLamp(
                modifier = Modifier.fillMaxSize().lampSize().alpha(alpha),
                blobCount = if (weak) 8 else 14,
                containerMode = LavaContainerMode.AMBIENT_BACKGROUND,
                speed = if (mode == "FULL") speed * 1.5f else speed,
                sensorReactive = false,
                mode = lampColors,
                physicsConfig = lampPhysics,
                shaderConfig = LavaShaderConfig(enabled = !weak),
                targetFps = if (weak) 30 else 60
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

/** Pushes the blobs apart more than usual. Where many overlap, their colours turn white. */
private val lampPhysics = LavaPhysicsConfig(softRepulsion = 260f)

private const val LAMP_SHORT_SIDE_PX = 540
private const val LAMP_WIDTH_FACTOR = 2f

/**
 * The lamp measures blobs and speed in pixels, so on a big screen they would be small and slow,
 * and it keeps them in the middle third. So it is laid out on a small canvas of a fixed size,
 * wider than the screen, and stretched. That also leaves far fewer pixels to draw.
 */
private fun Modifier.lampSize() = clipToBounds().layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val scale = (minOf(width, height) / LAMP_SHORT_SIDE_PX.toFloat()).coerceAtLeast(1f)
    val lamp = measurable.measure(
        Constraints.fixed(
            (width * LAMP_WIDTH_FACTOR / scale).roundToInt(),
            ceil(height / scale).toInt()
        )
    )
    layout(width, height) {
        lamp.placeWithLayer(((width - lamp.width * scale) / 2).roundToInt(), 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
