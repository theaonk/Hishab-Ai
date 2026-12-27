package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val HishabLightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = CrispWhite,
    primaryContainer = NavyContainer,
    onPrimaryContainer = DeepNavy,
    secondary = ProfitGreen,
    onSecondary = CrispWhite,
    secondaryContainer = ProfitGreenLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = AccentTeal,
    onTertiary = CrispWhite,
    tertiaryContainer = AccentTealLight,
    onTertiaryContainer = DeepNavy,
    error = LossRed,
    onError = CrispWhite,
    errorContainer = LossRedLight,
    onErrorContainer = Color(0xFF991B1B),
    background = SoftSlate,
    onBackground = TextPrimary,
    surface = CrispWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFFE2E8F0)
)

private val HishabShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HishabAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HishabLightColorScheme,
        typography = HishabTypography,
        shapes = HishabShapes,
        content = content
    )
}
