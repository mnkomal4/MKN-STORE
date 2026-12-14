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

private val MknLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldMintContainer,
    onPrimaryContainer = OnEmeraldMintContainer,
    secondary = GoldRich,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = EmeraldBright,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = DeepForestText,
    surface = PureWhiteSurface,
    onSurface = DeepForestText,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedSageText,
    outline = SoftOutline,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorCrimson
)

private val MknDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = EmeraldDeep,
    primaryContainer = EmeraldPrimary,
    onPrimaryContainer = EmeraldMintContainer,
    secondary = DarkGoldSecondary,
    onSecondary = OnGoldContainer,
    secondaryContainer = Color(0xFF4B3806),
    onSecondaryContainer = GoldContainer,
    tertiary = EmeraldBright,
    onTertiary = Color.White,
    background = DarkForestBackground,
    onBackground = DarkTextPrimary,
    surface = DarkForestSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF2D533C),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410)
)

val MknShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MknProvisionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MknDarkColorScheme else MknLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MknTypography,
        shapes = MknShapes,
        content = content
    )
}
