package com.declic.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class DeclicExtendedColors(
    val terracotta: Color,
    val terracottaContainer: Color,
    val onTerracottaContainer: Color,
    val slateBlue: Color,
    val slateBlueContainer: Color,
    val onSlateBlueContainer: Color,
)

private val LightExtendedColors = DeclicExtendedColors(
    terracotta = DeclicTerracottaLight,
    terracottaContainer = DeclicTerracottaContainerLight,
    onTerracottaContainer = DeclicOnTerracottaContainerLight,
    slateBlue = DeclicSlateLight,
    slateBlueContainer = DeclicSlateContainerLight,
    onSlateBlueContainer = DeclicOnSlateContainerLight,
)

private val DarkExtendedColors = DeclicExtendedColors(
    terracotta = DeclicTerracottaDark,
    terracottaContainer = DeclicTerracottaContainerDark,
    onTerracottaContainer = DeclicOnTerracottaContainerDark,
    slateBlue = DeclicSlateDark,
    slateBlueContainer = DeclicSlateContainerDark,
    onSlateBlueContainer = DeclicOnSlateContainerDark,
)

val LocalDeclicColors = staticCompositionLocalOf { LightExtendedColors }

private val DeclicLightColorScheme = lightColorScheme(
    primary = DeclicSageLight,
    onPrimary = DeclicOnSageLight,
    primaryContainer = DeclicSageContainerLight,
    onPrimaryContainer = DeclicOnSageContainerLight,
    secondary = DeclicSlateLight,
    onSecondary = DeclicOnSlateLight,
    secondaryContainer = DeclicSlateContainerLight,
    onSecondaryContainer = DeclicOnSlateContainerLight,
    tertiary = DeclicTerracottaLight,
    onTertiary = DeclicOnTerracottaLight,
    tertiaryContainer = DeclicTerracottaContainerLight,
    onTertiaryContainer = DeclicOnTerracottaContainerLight,
    background = DeclicBackgroundLight,
    onBackground = DeclicTextLight,
    surface = DeclicBackgroundLight,
    onSurface = DeclicTextLight,
    surfaceVariant = DeclicSurfaceContainerLowLight,
    onSurfaceVariant = DeclicTextVariantLight,
    surfaceContainerLowest = DeclicSurfaceLight,
    surfaceContainerLow = DeclicSurfaceContainerLowLight,
    surfaceContainer = DeclicSurfaceLight,
    surfaceContainerHigh = DeclicSurfaceLight,
    surfaceContainerHighest = DeclicSurfaceContainerLowLight,
    outline = DeclicOutlineLight,
    outlineVariant = DeclicBorderLight,
    // Gentle terracotta tone instead of alarming red
    error = DeclicTerracottaLight,
    onError = DeclicOnTerracottaLight,
    errorContainer = DeclicTerracottaContainerLight,
    onErrorContainer = DeclicOnTerracottaContainerLight,
)

private val DeclicDarkColorScheme = darkColorScheme(
    primary = DeclicSageDark,
    onPrimary = DeclicOnSageDark,
    primaryContainer = DeclicSageContainerDark,
    onPrimaryContainer = DeclicOnSageContainerDark,
    secondary = DeclicSlateDark,
    onSecondary = DeclicOnSlateDark,
    secondaryContainer = DeclicSlateContainerDark,
    onSecondaryContainer = DeclicOnSlateContainerDark,
    tertiary = DeclicTerracottaDark,
    onTertiary = DeclicOnTerracottaDark,
    tertiaryContainer = DeclicTerracottaContainerDark,
    onTertiaryContainer = DeclicOnTerracottaContainerDark,
    background = DeclicBackgroundDark,
    onBackground = DeclicTextDark,
    surface = DeclicBackgroundDark,
    onSurface = DeclicTextDark,
    surfaceVariant = DeclicSurfaceContainerLowDark,
    onSurfaceVariant = DeclicTextVariantDark,
    surfaceContainerLowest = DeclicBackgroundDark,
    surfaceContainerLow = DeclicSurfaceContainerLowDark,
    surfaceContainer = DeclicSurfaceDark,
    surfaceContainerHigh = DeclicSurfaceContainerDark,
    surfaceContainerHighest = DeclicSurfaceContainerDark,
    outline = DeclicOutlineDark,
    outlineVariant = DeclicBorderDark,
    error = DeclicTerracottaDark,
    onError = DeclicOnTerracottaDark,
    errorContainer = DeclicTerracottaContainerDark,
    onErrorContainer = DeclicOnTerracottaContainerDark,
)

@Composable
fun DeclicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DeclicDarkColorScheme else DeclicLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalDeclicColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DeclicTypography,
            shapes = DeclicShapes,
            content = content,
        )
    }
}

object DeclicTheme {
    val extendedColors: DeclicExtendedColors
        @Composable
        get() = LocalDeclicColors.current
}
