package com.drinkpace.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DrinkPaceColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF001014),
    secondary = Color(0xFF2979FF),
    background = Color(0xFF000000),
    surface = Color(0xFF121212),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    outline = Color(0xFF303030)
)

@Composable
fun DrinkPaceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DrinkPaceColors, content = content)
}
