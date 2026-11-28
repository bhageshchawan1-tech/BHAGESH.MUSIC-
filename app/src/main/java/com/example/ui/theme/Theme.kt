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
import com.example.data.model.ThemeMode

private val BhageshDarkColorScheme = darkColorScheme(
    primary = PurpleGlow,
    onPrimary = Color.White,
    primaryContainer = PurpleDeep,
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = PurpleElectric,
    onSecondary = VoidBlack,
    secondaryContainer = ObsidianCardElevated,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = RoyalGold,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    error = CoralAccent,
    onError = VoidBlack
)

private val BhageshLightColorScheme = lightColorScheme(
    primary = PurplePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9D5FF),
    onPrimaryContainer = Color(0xFF2E0249),
    secondary = PurpleSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = DaylightSurfaceVariant,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    error = Color(0xFFDC2626),
    onError = Color.White
)

val BhageshShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BhageshMusicTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) BhageshDarkColorScheme else BhageshLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BhageshTypography,
        shapes = BhageshShapes,
        content = content
    )
}
