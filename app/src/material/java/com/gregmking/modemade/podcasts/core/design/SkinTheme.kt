package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.ModemadeTheme
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.design.material.MaterialSignatureHaptics

/** The shared Pixel theme. */
@Composable
internal fun SkinTheme(mode: ThemeMode, content: @Composable () -> Unit) = ModemadeTheme(SelectedSkin, mode, content = content)

/** The fuller vibrations of the Pixel version, which take the VIBRATE permission. */
@Composable
internal fun SkinHaptics(content: @Composable () -> Unit) = MaterialSignatureHaptics(content)
