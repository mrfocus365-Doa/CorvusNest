package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = CrownGold,
    onPrimary = ObsidianBg,
    primaryContainer = CrownGoldContainer,
    onPrimaryContainer = CrownGold,
    secondary = WarmAlabaster,
    onSecondary = ObsidianBg,
    secondaryContainer = SlateElevated,
    onSecondaryContainer = WarmAlabaster,
    tertiary = StudioSage,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = WarmAlabaster,
    surface = CharcoalSurface,
    onSurface = WarmAlabaster,
    surfaceVariant = SlateCard,
    onSurfaceVariant = MutedPewter,
    outline = StudioOutline,
    outlineVariant = SlateElevated,
    error = StudioCrimson,
    onError = WarmAlabaster,
    errorContainer = StudioCrimsonContainer,
    onErrorContainer = StudioCrimson
)

private val StudioLightColorScheme = lightColorScheme(
    primary = LightCrownGold,
    onPrimary = LightCardSurface,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = DeepOnyxInk,
    secondary = DeepOnyxInk,
    onSecondary = LightPaperBg,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = DeepOnyxInk,
    tertiary = StudioSage,
    onTertiary = DeepOnyxInk,
    background = LightPaperBg,
    onBackground = DeepOnyxInk,
    surface = LightCardSurface,
    onSurface = DeepOnyxInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMutedInk,
    outline = LightMutedInk.copy(alpha = 0.35f),
    error = StudioCrimson,
    onError = LightCardSurface
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun CrownCultureTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CrownCultureTypography,
        shapes = StudioShapes,
        content = content
    )
}
