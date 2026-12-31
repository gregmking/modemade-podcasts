package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Flat: this only shows for an episode that isn't playing, and a wave means playing. */
@Composable
internal fun PlatformEpisodeProgress(progress: () -> Float, modifier: Modifier) = LinearProgressIndicator(
    progress = progress,
    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
    gapSize = 0.dp,
    drawStopIndicator = {},
    modifier = modifier.height(6.dp),
)
