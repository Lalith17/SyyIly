package com.syyily.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = MistGreen,
    onPrimaryContainer = DeepGreen,
    secondary = ForestGreen,
    background = WarmBackground,
    surface = WarmBackground,
    surfaceContainerLow = Color(0xFFF0F3EE),
)

private val DarkColorScheme = darkColorScheme(
    primary = ForestGreenDark,
    onPrimary = DeepGreen,
    primaryContainer = DeepGreen,
    onPrimaryContainer = MistGreen,
    secondary = ForestGreenDark,
    background = DarkBackground,
    surface = DarkBackground,
    surfaceContainerLow = DarkSurface,
)

@Composable
fun SyyIlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content,
    )
}
