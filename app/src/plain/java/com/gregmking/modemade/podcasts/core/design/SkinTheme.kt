package com.gregmking.modemade.podcasts.core.design

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.ModemadeTheme
import com.gregmking.modemade.design.api.ThemeMode

/** The skin's own theme and colors, with selected text and its handles in the accent rather than Compose's blue. */
@Composable
internal fun SkinTheme(mode: ThemeMode, content: @Composable () -> Unit) = ModemadeTheme(SelectedSkin, mode) {
    val accent = Modemade.tokens.colors.accent
    CompositionLocalProvider(LocalTextSelectionColors provides remember(accent) { TextSelectionColors(accent, accent.copy(alpha = 0.4f)) }, content = content)
}

/** The platform's own touch feedback is all this skin needs. */
@Composable
internal fun SkinHaptics(content: @Composable () -> Unit) = content()
