package com.fieldpunch.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class JobsiteExtendedColors(
    val isDark: Boolean,
    val canvas: Color,
    val card: Color,
    val input: Color,
    val hairline: Color,
    val muted: Color,
    val onCanvas: Color,
    val accent: Color,
    val accentPressed: Color,
    val danger: Color,
)

val LocalJobsiteColors = staticCompositionLocalOf {
    JobsiteExtendedColors(
        isDark = true,
        canvas = JobsiteDarkCanvas,
        card = JobsiteDarkCard,
        input = JobsiteDarkInput,
        hairline = JobsiteDarkHairline,
        muted = JobsiteDarkMuted,
        onCanvas = JobsiteDarkOnCanvas,
        accent = SafetyOrange,
        accentPressed = SafetyOrangePressed,
        danger = DangerRed,
    )
}

private val FieldPunchDarkColorScheme = darkColorScheme(
    primary = SafetyOrangeFilled,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1D0A),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = StatusOpenColor,
    onSecondary = Color.White,
    background = JobsiteDarkCanvas,
    onBackground = JobsiteDarkOnCanvas,
    surface = JobsiteDarkCard,
    onSurface = JobsiteDarkOnCanvas,
    surfaceVariant = JobsiteDarkInput,
    onSurfaceVariant = JobsiteDarkMuted,
    outline = JobsiteDarkHairline,
    outlineVariant = JobsiteDarkHairline,
    error = DangerRed,
    onError = Color.White,
)

private val FieldPunchLightColorScheme = lightColorScheme(
    primary = SafetyOrangeFilled,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = SafetyOrangeDarkText,
    secondary = StatusOpenColor,
    onSecondary = Color.White,
    background = JobsiteLightCanvas,
    onBackground = JobsiteLightOnCanvas,
    surface = JobsiteLightCard,
    onSurface = JobsiteLightOnCanvas,
    surfaceVariant = JobsiteLightInput,
    onSurfaceVariant = JobsiteLightMuted,
    outline = JobsiteLightHairline,
    outlineVariant = JobsiteLightHairline,
    error = DangerRedLight,
    onError = Color.White,
)

@Composable
fun FieldPunchTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val extended = if (darkTheme) {
        JobsiteExtendedColors(
            isDark = true,
            canvas = JobsiteDarkCanvas,
            card = JobsiteDarkCard,
            input = JobsiteDarkInput,
            hairline = JobsiteDarkHairline,
            muted = JobsiteDarkMuted,
            onCanvas = JobsiteDarkOnCanvas,
            accent = SafetyOrange,
            accentPressed = SafetyOrangePressed,
            danger = DangerRed,
        )
    } else {
        JobsiteExtendedColors(
            isDark = false,
            canvas = JobsiteLightCanvas,
            card = JobsiteLightCard,
            input = JobsiteLightInput,
            hairline = JobsiteLightHairline,
            muted = JobsiteLightMuted,
            onCanvas = JobsiteLightOnCanvas,
            accent = SafetyOrange,
            accentPressed = SafetyOrangePressed,
            danger = DangerRedLight,
        )
    }

    CompositionLocalProvider(LocalJobsiteColors provides extended) {
        MaterialTheme(
            colorScheme = if (darkTheme) FieldPunchDarkColorScheme else FieldPunchLightColorScheme,
            typography = FieldPunchTypography,
            content = content,
        )
    }
}
