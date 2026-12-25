package com.fieldpunch.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JobsiteDarkColors = darkColorScheme(
    primary = JobsiteColors.SafetyOrange,
    onPrimary = JobsiteColors.OnAccent,
    primaryContainer = JobsiteColors.SafetyOrangeContainer,
    onPrimaryContainer = JobsiteColors.OnAccent,
    inversePrimary = JobsiteColors.SafetyOrangePressed,
    secondary = JobsiteColors.SafetyOrange,
    onSecondary = JobsiteColors.OnAccent,
    secondaryContainer = JobsiteColors.SafetyOrangeContainer,
    onSecondaryContainer = JobsiteColors.OnAccent,
    tertiary = JobsiteColors.InProgress,
    onTertiary = JobsiteColors.OnAccent,
    tertiaryContainer = JobsiteColors.InProgress.copy(alpha = 0.18f),
    onTertiaryContainer = JobsiteColors.OnAccent,
    background = JobsiteColors.Canvas,
    onBackground = JobsiteColors.OnCanvas,
    surface = JobsiteColors.Card,
    onSurface = JobsiteColors.OnCanvas,
    surfaceVariant = JobsiteColors.Input,
    onSurfaceVariant = JobsiteColors.Muted,
    surfaceTint = Color.Transparent,
    inverseSurface = JobsiteColors.OnCanvas,
    inverseOnSurface = JobsiteColors.Canvas,
    error = JobsiteColors.Open,
    onError = JobsiteColors.OnAccent,
    errorContainer = JobsiteColors.Open.copy(alpha = 0.18f),
    onErrorContainer = JobsiteColors.OnAccent,
    outline = JobsiteColors.Hairline,
    outlineVariant = JobsiteColors.Hairline,
    scrim = Color.Black,
    surfaceBright = JobsiteColors.Card,
    surfaceDim = JobsiteColors.Canvas,
    surfaceContainer = JobsiteColors.Card,
    surfaceContainerHigh = JobsiteColors.Card,
    surfaceContainerHighest = JobsiteColors.Card,
    surfaceContainerLow = JobsiteColors.Input,
    surfaceContainerLowest = JobsiteColors.Canvas,
)

private val JobsiteShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun FieldPunchTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = JobsiteDarkColors,
        shapes = JobsiteShapes,
        content = content,
    )
}
