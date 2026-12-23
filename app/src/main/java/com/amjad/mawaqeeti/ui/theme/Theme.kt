package com.amjad.mawaqeeti.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Colors = darkColorScheme(primary = Accent, background = Night, surface = Night)

/** Always dark and the same on every TV, because the screens choose their colours for that. */
@Composable
fun ThemeMawaqeeti(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)
