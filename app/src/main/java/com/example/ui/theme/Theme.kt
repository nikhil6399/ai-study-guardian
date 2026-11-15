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

private val GuardianDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = NavyVoid,
    primaryContainer = ElectricBlue,
    onPrimaryContainer = Color.White,
    secondary = ElectricBlueSoft,
    onSecondary = NavyVoid,
    secondaryContainer = NavyCardElevated,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = VioletAI,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF281F5C),
    onTertiaryContainer = Color(0xFFE7DEFF),
    background = NavyVoid,
    onBackground = TextPrimaryDark,
    surface = NavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavyCard,
    onSurfaceVariant = TextSecondaryDark,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1C2C59),
    error = AlertCoral,
    onError = Color.White,
    errorContainer = Color(0xFF47131A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val GuardianLightColorScheme = lightColorScheme(
    primary = ElectricBlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = Color(0xFF001B4D),
    secondary = ElectricCyanLight,
    onSecondary = Color.White,
    secondaryContainer = LightCard,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = Color(0xFF5D3FD3),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCard,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E9F7),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val GuardianShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

enum class AppThemeMode {
    DARK, SYSTEM, LIGHT
}

@Composable
fun AIStudyGuardianTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) GuardianDarkColorScheme else GuardianLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GuardianTypography,
        shapes = GuardianShapes,
        content = content
    )
}
