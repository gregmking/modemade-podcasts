package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.ThemeMode

/** App-wide theme: the skin's, in the light or dark one you chose. */
@Composable
fun PodcastsTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) = SkinTheme(mode, content)
