package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GojeyLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = GoldPrimary,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldOnContainer,
    tertiary = EmeraldDeep,
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = TextPrimaryDark,
    surface = CreamSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CreamVariant,
    onSurfaceVariant = TextSecondaryMuted,
    outline = CreamOutline,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorCrimson
)

private val GojeyDarkColorScheme = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = EmeraldDeep,
    primaryContainer = EmeraldPrimary,
    onPrimaryContainer = EmeraldContainer,
    secondary = GoldLight,
    onSecondary = GoldOnContainer,
    secondaryContainer = Color(0xFF4F3B00),
    onSecondaryContainer = GoldContainer,
    tertiary = GoldBright,
    onTertiary = GoldOnContainer,
    background = DarkForestBackground,
    onBackground = TextOnDark,
    surface = DarkForestSurface,
    onSurface = TextOnDark,
    surfaceVariant = DarkForestVariant,
    onSurfaceVariant = TextMutedOnDark,
    outline = Color(0xFF345242),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410)
)

val GojeyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GojeyEqubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) GojeyDarkColorScheme else GojeyLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GojeyTypography,
        shapes = GojeyShapes,
        content = content
    )
}
