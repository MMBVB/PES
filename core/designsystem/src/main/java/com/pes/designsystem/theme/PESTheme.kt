package com.pes.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PESDarkColorScheme = darkColorScheme(
    primary = PESColors.SoftTeal,
    onPrimary = PESColors.MidnightNavy,
    secondary = PESColors.WarmSand,
    onSecondary = PESColors.MidnightNavy,
    background = PESColors.MidnightNavy,
    onBackground = PESColors.SoftWhite,
    surface = PESColors.Surface,
    onSurface = PESColors.SoftWhite,
    surfaceVariant = PESColors.SurfaceElevated,
    onSurfaceVariant = PESColors.TextSecondary,
    outline = PESColors.Divider
)

@Composable
fun PESTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PESDarkColorScheme,
        typography = PESTypography,
        shapes = PESMaterialShapes,
        content = content
    )
}
