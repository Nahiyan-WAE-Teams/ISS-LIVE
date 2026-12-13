package com.example.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.domain.model.ThemePreference

@Immutable
data class IssSemanticColors(
    val isDark: Boolean,
    val elevatedSurface: Color,
    val recessedTrack: Color,
    val subtleBorder: Color,
    val highlightRim: Color,
    val ambientGlow: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color
)

private val DarkSemanticColors = IssSemanticColors(
    isDark = true,
    elevatedSurface = ElevatedOrbitalSurface,
    recessedTrack = RecessedTrackSurface,
    subtleBorder = SubtleSurfaceBorder,
    highlightRim = HighlightRimBorder,
    ambientGlow = IceCyanAccent.copy(alpha = 0.14f),
    success = OrbitalSuccess,
    successContainer = OrbitalSuccessContainer,
    warning = OrbitalWarning,
    warningContainer = OrbitalWarningContainer,
    error = OrbitalError,
    errorContainer = OrbitalErrorContainer
)

private val LightSemanticColors = IssSemanticColors(
    isDark = false,
    elevatedSurface = DaylightElevatedSurface,
    recessedTrack = DaylightRecessedTrack,
    subtleBorder = DaylightBorder,
    highlightRim = DaylightHighlightRim,
    ambientGlow = DaylightAccent.copy(alpha = 0.10f),
    success = DaylightSuccess,
    successContainer = DaylightSuccessContainer,
    warning = DaylightWarning,
    warningContainer = DaylightWarningContainer,
    error = DaylightError,
    errorContainer = DaylightErrorContainer
)

val LocalIssColors = staticCompositionLocalOf { DarkSemanticColors }

private val IssDarkColorScheme = darkColorScheme(
    primary = IceCyanAccent,
    onPrimary = SpaceNavyDeep,
    primaryContainer = IceCyanContainer,
    onPrimaryContainer = PrimaryIceText,
    secondary = SecondarySlateText,
    onSecondary = SpaceNavyDeep,
    secondaryContainer = ElevatedOrbitalSurface,
    onSecondaryContainer = PrimaryIceText,
    background = SpaceNavyBackground,
    onBackground = PrimaryIceText,
    surface = PrimaryOrbitalSurface,
    onSurface = PrimaryIceText,
    surfaceVariant = SecondaryOrbitalSurface,
    onSurfaceVariant = SecondarySlateText,
    outline = SubtleSurfaceBorder,
    outlineVariant = SubtleSurfaceBorder.copy(alpha = 0.65f),
    error = OrbitalError,
    onError = SpaceNavyDeep,
    errorContainer = OrbitalErrorContainer,
    onErrorContainer = PrimaryIceText
)

private val IssLightColorScheme = lightColorScheme(
    primary = DaylightAccent,
    onPrimary = Color.White,
    primaryContainer = DaylightAccentContainer,
    onPrimaryContainer = DaylightPrimaryText,
    secondary = DaylightSecondaryText,
    onSecondary = Color.White,
    secondaryContainer = DaylightElevatedSurface,
    onSecondaryContainer = DaylightPrimaryText,
    background = DaylightBackground,
    onBackground = DaylightPrimaryText,
    surface = DaylightPrimarySurface,
    onSurface = DaylightPrimaryText,
    surfaceVariant = DaylightSecondarySurface,
    onSurfaceVariant = DaylightSecondaryText,
    outline = DaylightBorder,
    outlineVariant = DaylightBorder.copy(alpha = 0.65f),
    error = DaylightError,
    onError = Color.White,
    errorContainer = DaylightErrorContainer,
    onErrorContainer = DaylightPrimaryText
)

val IssShapes = Shapes(
    small = RoundedCornerShape(IssTokens.ControlRadius),
    medium = RoundedCornerShape(IssTokens.CardRadius),
    large = RoundedCornerShape(IssTokens.LargeBubbleRadius),
    extraLarge = RoundedCornerShape(IssTokens.LargeBubbleRadius)
)

@Composable
fun IssLiveTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) IssDarkColorScheme else IssLightColorScheme
    val semanticColors = if (useDarkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalIssColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = IssTypography,
            shapes = IssShapes,
            content = content
        )
    }
}
