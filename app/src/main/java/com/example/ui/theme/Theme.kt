package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JelloDarkColorScheme = darkColorScheme(
    primary = LimeJello,
    onPrimary = OnLimeJello,
    primaryContainer = LimeJelloContainer,
    onPrimaryContainer = LimeJelloBright,
    secondary = HardwoodAmber,
    onSecondary = Color(0xFF281500),
    secondaryContainer = HardwoodContainer,
    onSecondaryContainer = Color(0xFFFFD8AE),
    tertiary = ComboGold,
    onTertiary = ComboGoldDark,
    tertiaryContainer = Color(0xFF473700),
    onTertiaryContainer = Color(0xFFFFE580),
    background = TwilightCanvas,
    onBackground = TextPrimaryDark,
    surface = RoomSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = RoomSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = RoomOutline,
    error = AlertCoral,
    onError = Color(0xFF3B0509),
    errorContainer = AlertCoralContainer,
    onErrorContainer = Color(0xFFFFD5D5),
)

private val JelloLightColorScheme = lightColorScheme(
    primary = LightLimePrimary,
    onPrimary = Color.White,
    primaryContainer = LightLimeContainer,
    onPrimaryContainer = OnLimeJello,
    secondary = HardwoodAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3C4),
    onSecondaryContainer = HardwoodDeep,
    tertiary = Color(0xFFB38600),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF0B8),
    onTertiaryContainer = ComboGoldDark,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFFBAC8A8),
    error = Color(0xFFD32F2F),
    onError = Color.White,
)

@Composable
fun JelloKickTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme || isSystemInDarkTheme()) {
        JelloDarkColorScheme
    } else {
        JelloLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = JelloTypography,
        content = content,
    )
}
