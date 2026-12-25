package com.amjad.mawaqeeti.ui.components

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import java.time.LocalDateTime

/** One per minute. */
private val steps = listOf(
    0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1
)

/** Moves content that stands still for hours by up to [x] and [y] every minute, so nothing burns into the panel. */
fun Modifier.burnInShift(now: LocalDateTime, x: Dp, y: Dp): Modifier {
    val (stepX, stepY) = steps[(now.hour * 60 + now.minute) % steps.size]
    return offset(x * stepX, y * stepY)
}
