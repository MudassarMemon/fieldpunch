package com.fieldpunch.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SafetyOrange = Color(0xFFC45C26)
private val JobsiteGreen = Color(0xFF2F6B4F)
private val Ink = Color(0xFF1F2933)
private val Sand = Color(0xFFF6F1E8)
private val Card = Color(0xFFFFFBF6)

private val LightColors = lightColorScheme(
    primary = SafetyOrange,
    onPrimary = Color.White,
    secondary = JobsiteGreen,
    onSecondary = Color.White,
    background = Sand,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE8E0D4),
    onSurfaceVariant = Color(0xFF4B5563),
    error = Color(0xFFB91C1C),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE08A55),
    onPrimary = Color(0xFF2A1408),
    secondary = Color(0xFF7DCAA3),
    onSecondary = Color(0xFF0C2418),
    background = Color(0xFF161410),
    onBackground = Color(0xFFF3EDE3),
    surface = Color(0xFF221E19),
    onSurface = Color(0xFFF3EDE3),
)

@Composable
fun FieldPunchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
