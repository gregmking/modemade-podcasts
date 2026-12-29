package com.gregmking.modemade.podcasts.core.design

import com.gregmking.modemade.design.api.ModemadeTheme
import com.gregmking.modemade.design.api.ThemeMode as SharedThemeMode
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.Modemade

/** The skin's own theme, and wallpaper colors when you ask for them. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun SkinTheme(mode: ThemeMode, dark: Boolean, wallpaperColors: Boolean, content: @Composable () -> Unit) =
    ModemadeTheme(SelectedSkin, SharedThemeMode.valueOf(mode.name), dynamicColor = wallpaperColors) { SkinCompatibilityTheme(content) }

/**
 * Token bridge for specialized existing controls that still need Material composition locals
 * (navigation transitions, rich HTML/link text, progress/loading and platform dialogs).
 * Primary Nothing controls and chrome use Modemade's independent renderer, not this bridge.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SkinCompatibilityTheme(content: @Composable () -> Unit) {
    val tokens = Modemade.tokens
    val c = tokens.colors
    val t = tokens.typography
    val dark = c.page.luminance() < 0.5f
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val colors = base.copy(
        primary = c.accent, onPrimary = c.onAccent,
        primaryContainer = c.selected, onPrimaryContainer = c.onSelected,
        // Snackbar actions sit on the inverse surface. The normal accent is tuned for the page.
        inversePrimary = c.onSelected,
        secondary = c.secondaryText, onSecondary = c.surface,
        secondaryContainer = c.raised, onSecondaryContainer = c.onRaised,
        tertiary = c.accent, onTertiary = c.onAccent,
        tertiaryContainer = c.raised, onTertiaryContainer = c.onRaised,
        background = c.page, onBackground = c.onPage,
        surface = c.page, onSurface = c.onPage,
        surfaceVariant = c.raised, onSurfaceVariant = c.secondaryText,
        surfaceTint = c.surface, inverseSurface = c.selected, inverseOnSurface = c.onSelected,
        error = c.error, onError = if (dark) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
        errorContainer = c.raised, onErrorContainer = c.error,
        outline = c.outline, outlineVariant = c.outline.copy(alpha = .28f),
        surfaceBright = c.surface, surfaceDim = c.page,
        surfaceContainer = c.surface, surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.raised, surfaceContainerLow = c.page,
        surfaceContainerLowest = c.surface,
        primaryFixed = c.selected, primaryFixedDim = c.selected, onPrimaryFixed = c.onSelected,
        onPrimaryFixedVariant = c.onSelected, secondaryFixed = c.raised, secondaryFixedDim = c.raised,
        onSecondaryFixed = c.onRaised, onSecondaryFixedVariant = c.onRaised,
        tertiaryFixed = c.raised, tertiaryFixedDim = c.raised,
        onTertiaryFixed = c.onRaised, onTertiaryFixedVariant = c.onRaised,
    )
    val type = Typography(
        displayLarge = t.display, displayMedium = t.display, displaySmall = t.display,
        headlineLarge = t.display, headlineMedium = t.headline, headlineSmall = t.headline,
        titleLarge = t.title, titleMedium = t.section, titleSmall = t.section,
        bodyLarge = t.body, bodyMedium = t.body, bodySmall = t.supporting,
        labelLarge = t.label, labelMedium = t.label, labelSmall = t.caption,
    )
    // Material's theme would bring back its ripple.
    val indication = LocalIndication.current
    MaterialExpressiveTheme(
        colorScheme = colors, typography = type,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(0.dp), small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(12.dp),
            extraLarge = RoundedCornerShape(16.dp),
        ),
        motionScheme = MotionScheme.standard(),
    ) {
        // Without this, any text or icon that names no color, on a page that isn't inside a
        // Surface, falls back to black and can't be read in the dark theme.
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, LocalIndication provides indication, content = content)
    }
}
