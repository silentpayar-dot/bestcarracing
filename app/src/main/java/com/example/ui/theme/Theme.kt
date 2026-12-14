package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RacingDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = RacingVoid,
    primaryContainer = RacingCardElevated,
    onPrimaryContainer = TextPrimary,
    secondary = ChampionGold,
    onSecondary = RacingVoid,
    secondaryContainer = ColorTokens.GoldContainer,
    onSecondaryContainer = ChampionGold,
    tertiary = RacingRed,
    onTertiary = TextPrimary,
    tertiaryContainer = RacingRedDark,
    onTertiaryContainer = TextPrimary,
    background = RacingVoid,
    onBackground = TextPrimary,
    surface = RacingDeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = RacingCardSurface,
    onSurfaceVariant = TextSecondary,
    outline = RacingBorderGlow,
    error = TrackDanger,
    onError = TextPrimary,
)

private object ColorTokens {
    val GoldContainer = androidx.compose.ui.graphics.Color(0xFF332605)
}

val UltimateRacingShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun UltimateRacingTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RacingDarkColorScheme,
        typography = UltimateRacingTypography,
        shapes = UltimateRacingShapes,
        content = content,
    )
}
