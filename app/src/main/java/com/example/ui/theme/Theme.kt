package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SmsRelayDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = DeepBlack,
    primaryContainer = DarkNavyElevated,
    onPrimaryContainer = TextWhite,
    secondary = ActiveEmerald,
    onSecondary = DeepBlack,
    secondaryContainer = DarkNavySurface,
    onSecondaryContainer = TextSecondary,
    tertiary = NeonPurple,
    onTertiary = TextWhite,
    background = DeepBlack,
    onBackground = TextWhite,
    surface = MidnightNavy,
    onSurface = TextWhite,
    surfaceVariant = DarkNavySurface,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = CyberBlue,
    error = ErrorCrimson,
    onError = TextWhite,
)

private val SmsRelayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SmsRelayTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SmsRelayDarkColorScheme,
        typography = SmsRelayTypography,
        shapes = SmsRelayShapes,
        content = content,
    )
}
