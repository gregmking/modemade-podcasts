package com.gregmking.modemade.podcasts.core.design

import com.gregmking.modemade.design.api.Modemade
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.gregmking.modemade.design.api.AppArtworkTheme

/**
 * Lends [content] the colors of a cover, from its [seed]. How much of them it takes, and how one cover's give
 * way to the next's, is the skin's to say. [dark] overrides light and dark.
 */
@Composable
fun CoverTheme(seed: Int?, dark: Boolean? = null, content: @Composable () -> Unit) =
    AppArtworkTheme(seed?.let(::Color), dark = dark ?: Modemade.tokens.colors.isDark, enabled = true, content = content)
