package com.amjad.mawaqeeti.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.Dhikr
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.util.DhikrNow

private val CardHeight = 156.dp

/**
 * Always equally high, so nothing around it moves when the text changes. The remote skips it.
 *
 * @param grows for narrow screens that scroll: high enough for the longest text.
 */
@Composable
fun DhikrCard(now: DhikrNow, modifier: Modifier = Modifier, grows: Boolean = false) {
    Crossfade(
        now,
        modifier
            .fillMaxWidth()
            .then(if (grows) Modifier.heightIn(min = CardHeight) else Modifier.height(CardHeight))
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
        animationSpec = tween(800),
        label = "dhikr"
    ) { (kind, dhikr) -> DhikrText(kind, dhikr, grows) }
}

@Composable
private fun DhikrText(kind: DhikrKind, dhikr: Dhikr, grows: Boolean) {
    val isArabic = LocalConfiguration.current.locales[0].language == "ar"
    Column(
        (if (grows) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CardText(stringResource(kind.title), 15.dp, Accent, FontWeight.Bold)
        Column(
            if (grows) Modifier.padding(vertical = 12.dp) else Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CardText(dhikr.text, arabicSize(dhikr.text, withTranslation = !isArabic), Color.White, FontWeight.Bold)
            if (!isArabic) CardText(dhikr.translation, 13.dp, Color.White.copy(alpha = 0.8f))
        }
        val source = if (isArabic) dhikr.source else dhikr.sourceEn
        CardText(
            if (dhikr.count == 1) source
            else pluralStringResource(R.plurals.dhikr_count, dhikr.count, dhikr.count.toString()) + "  •  " + source,
            13.dp, Color.White.copy(alpha = 0.7f)
        )
    }
}

private val DhikrKind.title: Int
    get() = when (this) {
        DhikrKind.AFTER_ADHAN -> R.string.dhikr_after_adhan
        DhikrKind.MORNING -> R.string.dhikr_morning
        DhikrKind.EVENING -> R.string.dhikr_evening
        DhikrKind.GENERAL -> R.string.dhikr_general
    }

/** The longest text still fits, and a short one is easy to read from the sofa. */
private fun arabicSize(text: String, withTranslation: Boolean): Dp {
    val letters = text.count { it.isLetter() || it == ' ' }
    return when {
        letters <= 45 -> if (withTranslation) 26.dp else 32.dp
        letters <= 85 -> if (withTranslation) 20.dp else 26.dp
        else -> if (withTranslation) 15.dp else 22.dp
    }
}

/** Sized by the card and not by the font size of the TV, because the card cannot grow. */
@Composable
private fun CardText(text: String, size: Dp, color: Color, weight: FontWeight = FontWeight.Normal) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(
        text, color = color, fontSize = fontSize, lineHeight = fontSize * 1.4f, fontWeight = weight,
        textAlign = TextAlign.Center, style = TextStyle(textDirection = TextDirection.Content)
    )
}
