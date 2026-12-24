package com.amjad.mawaqeeti.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.DeviceUtils
import com.example.lavalamp.LavaContainerMode
import com.example.lavalamp.LavaGravity
import com.example.lavalamp.LavaLamp
import com.example.lavalamp.LavaMode
import com.example.lavalamp.LavaPhysicsConfig
import com.example.lavalamp.LavaShaderConfig
import com.example.lavalamp.LavaViscosity
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random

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
            val gathering = rememberGathering()
            LavaLamp(
                modifier = Modifier.fillMaxSize().lampSize().alpha(alpha),
                blobCount = if (weak) 16 else 22,
                blobScale = if (weak) 0.6f else 0.52f,
                containerMode = LavaContainerMode.AMBIENT_BACKGROUND,
                speed = if (mode == "FULL") calmSpeed * 1.5f else calmSpeed,
                sensorReactive = false,
                gravityMode = if (gathering) LavaGravity.UP else LavaGravity.DOWN, // see partingPhysics
                viscosity = LavaViscosity.WATER,
                mode = lampColors,
                physicsConfig = if (gathering) gatheringPhysics else partingPhysics,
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

/**
 * True while near blobs pull each other together, false while they push each other away. It changes
 * every few seconds, after a random time, so that some blobs meet and melt together while others
 * stay alone. With only one of the two they end as a single lump, or evenly spread.
 */
@Composable
private fun rememberGathering(): Boolean {
    var gathering by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(if (gathering) Random.nextLong(2_000, 4_000) else Random.nextLong(1_000, 2_000))
                gathering = !gathering
            }
        }
    }
    return gathering
}

/** The small weight with little damping lets blobs turn slowly, without a jerk when the force changes. */
private val gatheringPhysics =
    LavaPhysicsConfig(damping = 0.99f, softRepulsion = 260f, smoothingWeight = 0.01f)

/**
 * The library always pulls near blobs together, and has no setting for that. A negative weight turns
 * its forces around. Gravity and the push of blobs that overlap turn around too, so those two are
 * given the other way round: the blobs still rise.
 */
private val partingPhysics =
    LavaPhysicsConfig(damping = 0.99f, softRepulsion = -260f, smoothingWeight = -0.01f)

private const val LAMP_SHORT_SIDE_PX = 400
private const val LAMP_WIDTH_FACTOR = 1.2f
private const val LAMP_MAX_SPEED = 0.45f

/** The library's speed is in pixels, and was chosen on a canvas 540 pixels high. */
private const val LAMP_SPEED_FACTOR = LAMP_SHORT_SIDE_PX / 540f

/**
 * The lamp measures blobs and speed in pixels, so on a big screen they would be small and slow,
 * and they start in the middle. So it is laid out on a small canvas of a fixed size, a little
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
