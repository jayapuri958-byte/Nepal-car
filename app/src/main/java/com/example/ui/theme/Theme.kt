package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NepalDarkColorScheme = darkColorScheme(
    primary = NepalCrimson,
    onPrimary = EverestSnow,
    primaryContainer = NepalCrimsonDark,
    onPrimaryContainer = EverestSnow,
    secondary = GlacierBlue,
    onSecondary = ObsidianNight,
    secondaryContainer = GlacierBlueDeep,
    onSecondaryContainer = EverestSnow,
    tertiary = AlpineGold,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = EverestSnow,
    surface = SlateSurface,
    onSurface = EverestSnow,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = MutedSteel,
    outline = SlateOutline,
    error = DangerFlame,
    onError = EverestSnow,
)

private val RacingShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CarRacingNepalTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NepalDarkColorScheme,
        typography = RacingTypography,
        shapes = RacingShapes,
        content = content,
    )
}
