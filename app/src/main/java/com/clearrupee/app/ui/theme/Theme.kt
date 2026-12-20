package com.clearrupee.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.clearrupee.app.domain.model.ThemeMode

data class ClearRupeeExtendedColors(
    val warning: Color,
    val heroTint: Color,
    val segmentedActive: Color,
    val isDark: Boolean
)

val LocalClearRupeeColors = staticCompositionLocalOf {
    ClearRupeeExtendedColors(
        warning = AmberLightWarning,
        heroTint = EmeraldHeroTintLight,
        segmentedActive = SegmentedActiveLight,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLightPrimary,
    onPrimary = EmeraldLightOnPrimary,
    primaryContainer = EmeraldLightPrimaryContainer,
    onPrimaryContainer = EmeraldLightOnPrimaryContainer,
    secondary = EmeraldLightPrimary,
    onSecondary = EmeraldLightOnPrimary,
    secondaryContainer = EmeraldLightPrimaryContainer,
    onSecondaryContainer = EmeraldLightOnPrimaryContainer,
    tertiary = EmeraldLightPrimary,
    onTertiary = EmeraldLightOnPrimary,
    tertiaryContainer = EmeraldLightPrimaryContainer,
    onTertiaryContainer = EmeraldLightOnPrimaryContainer,
    background = SlateLightBackground,
    onBackground = SlateLightTextPrimary,
    surface = SlateLightSurface,
    onSurface = SlateLightTextPrimary,
    surfaceVariant = SlateLightSurfaceVariant,
    onSurfaceVariant = SlateLightTextSecondary,
    surfaceContainerLowest = SlateLightSurface,
    surfaceContainerLow = SlateLightSurface,
    surfaceContainer = SlateLightBackground,
    surfaceContainerHigh = SlateLightSurfaceVariant,
    surfaceContainerHighest = SlateLightSurfaceVariant,
    outline = SlateLightOutline,
    outlineVariant = SlateLightOutline,
    inverseSurface = Color(0xFF0F172A),
    inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = EmeraldDarkPrimary,
    error = CrimsonLightError,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = EmeraldDarkOnPrimary,
    primaryContainer = EmeraldDarkPrimaryContainer,
    onPrimaryContainer = EmeraldDarkOnPrimaryContainer,
    secondary = EmeraldDarkPrimary,
    onSecondary = EmeraldDarkOnPrimary,
    secondaryContainer = EmeraldDarkPrimaryContainer,
    onSecondaryContainer = EmeraldDarkOnPrimaryContainer,
    tertiary = EmeraldDarkPrimary,
    onTertiary = EmeraldDarkOnPrimary,
    tertiaryContainer = EmeraldDarkPrimaryContainer,
    onTertiaryContainer = EmeraldDarkOnPrimaryContainer,
    background = SlateDarkBackground,
    onBackground = SlateDarkTextPrimary,
    surface = SlateDarkSurface,
    onSurface = SlateDarkTextPrimary,
    surfaceVariant = SlateDarkSurfaceVariant,
    onSurfaceVariant = SlateDarkTextSecondary,
    surfaceContainerLowest = SlateDarkBackground,
    surfaceContainerLow = SlateDarkSurface,
    surfaceContainer = SlateDarkSurface,
    surfaceContainerHigh = SlateDarkSurfaceVariant,
    surfaceContainerHighest = SlateDarkSurfaceVariant,
    outline = SlateDarkOutline,
    outlineVariant = SlateDarkOutline,
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF0F172A),
    inversePrimary = EmeraldLightPrimary,
    error = CrimsonDarkError,
    onError = Color(0xFF450A0A)
)

@Composable
fun ClearRupeeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extendedColors = ClearRupeeExtendedColors(
        warning = if (useDark) AmberDarkWarning else AmberLightWarning,
        heroTint = if (useDark) EmeraldHeroTintDark else EmeraldHeroTintLight,
        segmentedActive = if (useDark) SegmentedActiveDark else SegmentedActiveLight,
        isDark = useDark
    )

    CompositionLocalProvider(LocalClearRupeeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClearRupeeTypography,
            content = content
        )
    }
}
