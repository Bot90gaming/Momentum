package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MomentumLightColorScheme = lightColorScheme(
    primary = Neutral800,
    onPrimary = Neutral50,
    primaryContainer = Neutral100,
    onPrimaryContainer = Neutral800,
    secondary = Neutral700,
    onSecondary = Neutral50,
    secondaryContainer = Neutral200,
    onSecondaryContainer = Neutral800,
    tertiary = Neutral500,
    onTertiary = Neutral50,
    tertiaryContainer = Neutral100,
    onTertiaryContainer = Neutral700,
    background = Neutral50,
    onBackground = Neutral800,
    surface = PureWhite,
    onSurface = Neutral800,
    surfaceVariant = Neutral100,
    onSurfaceVariant = Neutral500,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Neutral50,
    surfaceContainer = Neutral100,
    surfaceContainerHigh = Neutral200,
    surfaceContainerHighest = Neutral300,
    outline = Neutral300,
    outlineVariant = Neutral200,
    inverseSurface = Neutral800,
    inverseOnSurface = Neutral50,
    inversePrimary = Neutral50,
    error = ErrorDark,
    onError = Neutral50
)

private val MomentumDarkColorScheme = darkColorScheme(
    primary = Neutral50,
    onPrimary = Neutral800,
    primaryContainer = Neutral700,
    onPrimaryContainer = Neutral50,
    secondary = Neutral200,
    onSecondary = Neutral800,
    secondaryContainer = Neutral600,
    onSecondaryContainer = Neutral50,
    tertiary = Neutral400,
    onTertiary = Neutral800,
    tertiaryContainer = Neutral700,
    onTertiaryContainer = Neutral200,
    background = Neutral800,
    onBackground = Neutral50,
    surface = Neutral700,
    onSurface = Neutral50,
    surfaceVariant = Neutral600,
    onSurfaceVariant = Neutral400,
    surfaceContainerLowest = Neutral800,
    surfaceContainerLow = Neutral800,
    surfaceContainer = Neutral700,
    surfaceContainerHigh = Neutral600,
    surfaceContainerHighest = Neutral500,
    outline = Neutral500,
    outlineVariant = Neutral600,
    inverseSurface = Neutral50,
    inverseOnSurface = Neutral800,
    inversePrimary = Neutral800,
    error = ErrorLight,
    onError = Neutral800
)

private val MomentumShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MomentumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MomentumDarkColorScheme else MomentumLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MomentumTypography,
        shapes = MomentumShapes,
        content = content
    )
}
