package com.phoneclear.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Green = Color(0xFF2E7D32)
val GreenDark = Color(0xFF1B5E20)
val Orange = Color(0xFFEF6C00)
val Red = Color(0xFFC62828)

private val Light = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = GreenDark,
    secondary = Color(0xFF00796B),
    background = Color(0xFFF4F8F4),
    surface = Color.White,
    surfaceVariant = Color(0xFFE8F0E8),
    error = Red,
)

private val Dark = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF00390A),
    primaryContainer = Color(0xFF1B5E20),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = Color(0xFF80CBC4),
    background = Color(0xFF101410),
    surface = Color(0xFF1A201A),
    surfaceVariant = Color(0xFF263026),
    error = Color(0xFFEF9A9A),
)

/** Colour for a fill level: green → orange → red. */
fun levelColor(fraction: Float): Color = when {
    fraction < 0.70f -> Green
    fraction < 0.88f -> Orange
    else -> Red
}

@Composable
fun PhoneClearTheme(content: @Composable () -> Unit) {
    // Fixed palette (not dynamic): looks the same on old and new Android versions
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
