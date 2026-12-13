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

private val LightRegistryColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = PureWhite,
    primaryContainer = SoftBlueContainer,
    onPrimaryContainer = RoyalBlueDark,
    secondary = AzureBlue,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFE7F1FD),
    onSecondaryContainer = RoyalBlue,
    tertiary = SealGold,
    onTertiary = PureWhite,
    tertiaryContainer = SealGoldLight,
    onTertiaryContainer = Color(0xFF5E4108),
    background = IceBlueSurface,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = Color(0xFFEBF2FA),
    onSurfaceVariant = SlateMuted,
    outline = MistBlueBorder,
    outlineVariant = Color(0xFFE4ECF5),
    error = StatusCancelledFg,
    onError = PureWhite,
    errorContainer = StatusCancelledBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkRegistryColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = PureWhite,
    secondary = Color(0xFF9AC7FF),
    onSecondary = DarkOnPrimary,
    secondaryContainer = Color(0xFF163558),
    onSecondaryContainer = Color(0xFFD6E8FF),
    tertiary = Color(0xFFE7BE6B),
    onTertiary = Color(0xFF3E2A00),
    tertiaryContainer = Color(0xFF593E07),
    onTertiaryContainer = SealGoldLight,
    background = DarkCanvas,
    onBackground = Color(0xFFEBF2FA),
    surface = DarkSurface,
    onSurface = Color(0xFFEBF2FA),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA9BDD4),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E324B),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val RegistryShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BiharRegistryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkRegistryColorScheme else LightRegistryColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RegistryShapes,
        content = content
    )
}
