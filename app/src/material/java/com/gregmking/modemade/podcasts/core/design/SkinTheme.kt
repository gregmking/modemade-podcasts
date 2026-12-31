package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.ModemadeTheme
import com.gregmking.modemade.design.api.ThemeMode

/** The shared Pixel theme. */
@Composable
internal fun SkinTheme(mode: ThemeMode, content: @Composable () -> Unit) = ModemadeTheme(SelectedSkin, mode, content = content)
