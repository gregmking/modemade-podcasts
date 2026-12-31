package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gregmking.modemade.design.api.AppProgressLine

/** The same line as a download's. */
@Composable
internal fun PlatformEpisodeProgress(progress: () -> Float, modifier: Modifier) = AppProgressLine(progress, modifier)
