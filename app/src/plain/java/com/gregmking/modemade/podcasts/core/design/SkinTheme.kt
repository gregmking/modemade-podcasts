package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.ModemadeTheme
import com.gregmking.modemade.design.api.ThemeMode

/** The skin's own theme and colors. */
@Composable
internal fun SkinTheme(mode: ThemeMode, content: @Composable () -> Unit) = ModemadeTheme(SelectedSkin, mode, content = content)

/** The platform's own touch feedback is all this skin needs. */
@Composable
internal fun SkinHaptics(content: @Composable () -> Unit) = content()
