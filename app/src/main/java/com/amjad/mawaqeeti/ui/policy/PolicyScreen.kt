package com.amjad.mawaqeeti.ui.policy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night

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
    TextAction(stringResource(R.string.policy_accept), onAccept, first, fontSize = 20)
    TextAction(stringResource(R.string.policy_decline), onDecline, fontSize = 20)
}

/** To read again from the settings. */
@Composable
fun PolicyReadScreen(onBack: () -> Unit) = Box(Modifier.fillMaxSize().background(Night)) {
    PolicyText(stringResource(R.string.policy_hint_read)) { first ->
        TextAction(stringResource(R.string.back), onBack, first, fontSize = 20)
    }
}

/**
 * The buttons come after the text, so the remote passes all of it on the way to them.
 *
 * @param buttons gets the modifier for the one that the remote reaches first.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PolicyText(hint: String, buttons: @Composable RowScope.(first: Modifier) -> Unit) {
    val scroll = rememberScrollState()
    var atButtons by remember { mutableStateOf(false) }
    // Focus alone scrolls just far enough, and many TVs cut off the edge of the picture
    LaunchedEffect(atButtons) { if (atButtons) scroll.animateScrollTo(scroll.maxValue) }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 780.dp).verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Text(
                stringResource(R.string.policy_title),
                color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold
            )
            Text(hint, Modifier.padding(top = 4.dp, bottom = 14.dp), color = Accent, fontSize = 16.sp)
            SECTIONS.forEachIndexed { index, (title, text) ->
                Section(stringResource(title), stringResource(text), if (index == 0) Modifier.initialFocus() else Modifier)
            }
            val firstButton = remember { FocusRequester() }
            Row(
                Modifier.padding(top = 14.dp).align(Alignment.CenterHorizontally)
                    .onFocusChanged { atButtons = it.hasFocus }
                    .focusProperties { enter = { firstButton } }
                    .focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) { buttons(Modifier.focusRequester(firstButton)) }
        }
    }
}

/** Takes the focus only so that the remote can scroll the text. */
@Composable
private fun Section(title: String, text: String, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().padding(vertical = 4.dp)
            .border(2.dp, if (focused) Accent else Color.Transparent, shape)
            .background(Color.White.copy(alpha = if (focused) 0.12f else 0.05f), shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(text, Modifier.padding(top = 4.dp), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, lineHeight = 24.sp)
    }
}
