package com.example.myapplication.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.myapplication.utils.ThemeStateManager

val LocalNexusColors = staticCompositionLocalOf { NexusColors.Dark }

private val LightColorScheme = lightColorScheme(
    primary = NexusCyanLight,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    secondary = androidx.compose.ui.graphics.Color(0xFFFF6B6B),
    background = androidx.compose.ui.graphics.Color(0xFFF5F5F5),
    surface = androidx.compose.ui.graphics.Color.White,
    onBackground = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
    onSurface = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
)

private val DarkColorScheme = darkColorScheme(
    primary = NexusCyan,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    secondary = androidx.compose.ui.graphics.Color(0xFFFF6B6B),
    background = androidx.compose.ui.graphics.Color(0xFF0A0E27),
    surface = androidx.compose.ui.graphics.Color(0xFF1A1F3A),
    onBackground = androidx.compose.ui.graphics.Color.White,
    onSurface = androidx.compose.ui.graphics.Color.White,
)

@Composable
fun NexusTheme(
    darkTheme: Boolean = ThemeStateManager.isDarkTheme,
    content: @Composable () -> Unit
) {
    val nexusColors = if (darkTheme) NexusColors.Dark else NexusColors.Light
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalNexusColors provides nexusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
