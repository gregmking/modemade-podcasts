package com.gregmking.modemade.podcasts.feature.player

import com.gregmking.modemade.design.api.AppChoice
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.Choice
import com.gregmking.modemade.design.api.UiSymbol
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics

/**
 * Audio / Video toggle for episodes that publish a video stream in their RSS feed.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AudioVideoToggle(
    isVideo: Boolean,
    onSelectVideo: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberUiHaptics()
    AppChoice(listOf(
        Choice(stringResource(R.string.mode_audio), icon = { AppSymbol(UiSymbol.Headphones) }),
        Choice(stringResource(R.string.mode_video), icon = { AppSymbol(UiSymbol.Video) }),
    ), if (isVideo) 1 else 0, { if ((it == 1) != isVideo) { haptics(UiHaptic.Select); onSelectVideo(it == 1) } },
        modifier.widthIn(max = 320.dp))
}
