package com.amjad.mawaqeeti.ui.policy

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import kotlinx.coroutines.launch

/** Keep it true: it has to name everything the app stores and sends. See PRIVACY_POLICY_VERSION. */
private val SECTIONS = listOf(
    R.string.policy_device_title to R.string.policy_device_text,
    R.string.policy_times_title to R.string.policy_times_text,
    R.string.policy_location_title to R.string.policy_location_text,
    R.string.policy_services_title to R.string.policy_services_text,
    R.string.policy_delete_title to R.string.policy_delete_text,
    R.string.policy_contact_title to R.string.policy_contact_text
)

/** Asks for consent. Only the accept button gives it; leaving in any other way does not. */
@Composable
fun PolicyContent(onAccept: () -> Unit, onDecline: () -> Unit) = PolicyText(stringResource(R.string.policy_hint_consent)) { first ->
    TextAction(stringResource(R.string.policy_accept), onAccept, first, fontSize = buttonSize())
    TextAction(stringResource(R.string.policy_decline), onDecline, fontSize = buttonSize())
}

/** The longer text still fits on a narrow phone with large letters. */
@Composable
private fun buttonSize(): Int = if (isPhone()) 16 else 20

/** To read again from the settings. */
@Composable
fun PolicyReadScreen(onBack: () -> Unit) = Box(Modifier.fillMaxSize().background(Night)) {
    PolicyText(stringResource(R.string.policy_hint_read)) { first ->
        TextAction(stringResource(R.string.back), onBack, first, fontSize = 20)
    }
}

/**
 * One page of text above the buttons. The remote starts on the text: down reads on, and at the
 * end it leads to the buttons, so all of the text is passed on the way to them.
 *
 * @param buttons gets the modifier for the one that the remote reaches first.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PolicyText(hint: String, buttons: @Composable (first: Modifier) -> Unit) {
    val firstButton = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 780.dp).padding(horizontal = 24.dp, vertical = 28.dp)) {
            Text(
                stringResource(R.string.policy_title),
                color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                // Takes two lines on a phone
                lineHeight = if (isPhone()) 38.sp else TextUnit.Unspecified
            )
            Text(hint, Modifier.padding(top = 4.dp, bottom = 12.dp), color = Accent, fontSize = 16.sp)
            ReadingArea(Modifier.weight(1f).fillMaxWidth()) {
                SECTIONS.forEach { (title, text) ->
                    Text(stringResource(title), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(text), Modifier.padding(top = 2.dp, bottom = 16.dp),
                        color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, lineHeight = 25.sp
                    )
                }
            }
            ButtonRow(
                Modifier.padding(top = 12.dp).align(Alignment.CenterHorizontally)
                    .focusProperties { enter = { firstButton } }
                    .focusGroup()
            ) { buttons(Modifier.focusRequester(firstButton)) }
        }
    }
}

/** Takes the focus only so that the arrows of the remote can scroll it. The bar at its side shows how far. */
@Composable
private fun ReadingArea(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    var target by remember { mutableIntStateOf(0) }

    /** @return false at the end of the text, where the arrow leaves it. */
    fun read(direction: Int, held: Boolean): Boolean {
        val from = if (scroll.isScrollInProgress) target else scroll.value
        val next = (from + direction * scroll.viewportSize / 2).coerceIn(0, scroll.maxValue)
        // A held arrow stops at the end, so that it does not run on to the buttons
        if (next == from) return held || scroll.isScrollInProgress
        target = next
        scope.launch { scroll.animateScrollTo(next) }
        return true
    }

    Column(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionDown -> 1
                    Key.DirectionUp -> -1
                    else -> return@onKeyEvent false
                }
                event.type == KeyEventType.KeyDown && read(direction, held = event.nativeKeyEvent.repeatCount > 0)
            }
            .initialFocus()
            .focusable()
            .drawWithContent {
                drawContent()
                if (scroll.maxValue > 0) {
                    val width = 4.dp.toPx()
                    val left = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - width
                    val whole = size.height + scroll.maxValue
                    val round = CornerRadius(width / 2)
                    drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(left, 0f), Size(width, size.height), round)
                    drawRoundRect(
                        if (focused) Accent else Color.White.copy(alpha = 0.4f),
                        Offset(left, size.height * scroll.value / whole),
                        Size(width, size.height * size.height / whole), round
                    )
                }
            }
            .verticalScroll(scroll)
            .padding(end = 24.dp),
        content = content
    )
}
