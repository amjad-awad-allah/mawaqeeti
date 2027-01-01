package com.amjad.mawaqeeti.ui.components

import android.view.View
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.DeviceUtils
import java.util.WeakHashMap
import kotlin.math.abs

/**
 * Anything that can be pressed. The one place that decides how the item under the TV remote
 * looks: solid colour, dark text, a white ring and a little bigger. Content must take its
 * colour from [LocalContentColor], which changes with it.
 */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    focusedScale: Float = 1.06f,
    role: Role = Role.Button,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    // Not from interactionSource: it misses an item that gets the focus the moment it appears
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) focusedScale else 1f, label = "focus")

    val background = when {
        focused -> Accent
        selected -> Accent.copy(alpha = 0.18f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            // The ring and its gap always take up room, so nothing moves when focus does
            .border(3.dp, if (focused) Color.White else Color.Transparent, shape)
            .padding(5.dp)
            .clip(shape)
            .background(background)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource, LocalIndication.current, role = role, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(
            LocalContentColor provides when {
                focused -> Night
                selected -> Accent
                else -> Color.White
            }
        ) { content() }
    }
}

@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    fontSize: Int = 16
) {
    Pressable(onClick, modifier, selected) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(text, fontWeight = FontWeight.Bold, fontSize = fontSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun IconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp
) {
    Pressable(
        onClick, modifier.size(size),
        shape = CircleShape, focusedScale = 1.12f, contentPadding = PaddingValues(0.dp)
    ) {
        Icon(icon, contentDescription, Modifier.size(22.dp))
    }
}

/** A full-width row: title, optional second line, and something at the end. */
@Composable
fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    role: Role = Role.Button,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Pressable(
        onClick, modifier.fillMaxWidth(), selected,
        focusedScale = 1.02f, role = role, contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (subtitle != null) {
                    Text(subtitle, color = LocalContentColor.current.copy(alpha = 0.7f), fontSize = 13.sp)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(14.dp))
                trailing()
            }
        }
    }
}

/** The switch and the radio button below take no focus of their own, so the row keeps it. */
@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ActionRow(title, { onChange(!checked) }, subtitle = subtitle, role = Role.Switch, trailing = {
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Accent,
                checkedTrackColor = Color(0xFF14534A),
                checkedBorderColor = Color(0xFF14534A),
                uncheckedThumbColor = Color(0xFFB0B8C0),
                uncheckedTrackColor = Color(0xFF26323D),
                uncheckedBorderColor = Color(0xFF7A8794)
            )
        )
    })
}

@Composable
fun ChoiceRow(title: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ActionRow(
        title, onClick, modifier, selected = selected, role = Role.RadioButton,
        leading = {
            val color = LocalContentColor.current
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = color, unselectedColor = color.copy(alpha = 0.6f))
            )
        }
    )
}

/**
 * Puts the remote on an item as soon as a screen opens. Without it nothing is highlighted
 * until the first key press.
 */
@Composable
fun Modifier.initialFocus(key: Any? = Unit): Modifier {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        // The item has to be on screen first, and right after a settings page the window is not ready
        for (attempt in 1..FOCUS_ATTEMPTS) {
            withFrameNanos { }
            if (attempt > 1 && focused) break
            runCatching { requester.requestFocus() }
        }
    }
    return focusRequester(requester).onFocusChanged { focused = it.isFocused }
}

private const val FOCUS_ATTEMPTS = 20

/** Three dots that light up one after the other, for work whose length is not known. */
@Composable
fun LoadingDots(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val turn by rememberInfiniteTransition(label = "dots").animateFloat(
        initialValue = 0f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)), label = "dots"
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { dot ->
            Box(
                Modifier
                    .size(9.dp)
                    .graphicsLayer {
                        val distance = abs(turn - dot - 0.5f).let { minOf(it, 3f - it) }
                        val light = (1f - distance).coerceAtLeast(0f)
                        alpha = 0.3f + 0.7f * light
                        scaleX = 0.8f + 0.4f * light
                        scaleY = scaleX
                    }
                    .background(color, CircleShape)
            )
        }
    }
}

/** See [DeviceUtils.isPhone]. */
@Composable
fun isPhone(): Boolean {
    val context = LocalContext.current
    return remember(context) { DeviceUtils.isPhone(context) }
}

/** Buttons side by side. On a phone, those that do not fit go below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonRow(modifier: Modifier = Modifier, buttons: @Composable () -> Unit) {
    if (isPhone()) {
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) { buttons() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) { buttons() }
    }
}

/** How many [KeepScreenOn] each view has. Screens share one view, and overlap while one replaces another. */
private val keepingOn = WeakHashMap<View, Int>()

/** The TV's own screensaver does not start while this is shown. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        fun count(change: Int) {
            val users = (keepingOn[view] ?: 0) + change
            keepingOn[view] = users
            view.keepScreenOn = users > 0
        }
        count(+1)
        onDispose { count(-1) }
    }
}
