package com.kurir.spxtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = SpxOrangeDark,
    onPrimary = Color.Black,
    secondary = Color(0xFF90CAF9),
    background = DarkBackground,
    surface = Color(0xFF1C1F24)
)

private val LightColorScheme = lightColorScheme(
    primary = SpxOrange,
    onPrimary = Color.White,
    secondary = SpxNavy,
    background = LightBackground,
    surface = Color.White
)

@Composable
fun SpxDropOffTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
