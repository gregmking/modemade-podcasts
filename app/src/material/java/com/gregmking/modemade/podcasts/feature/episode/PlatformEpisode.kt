package com.gregmking.modemade.podcasts.feature.episode

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.segmentedColors

/** The way to an episode's transcript. [note] says where it is from. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformTranscriptRow(title: String, note: String?, modifier: Modifier, download: EpisodeDownload?, onClick: () -> Unit) {
    val haptics = rememberUiHaptics()
    SegmentedListItem(
        onClick = { haptics(UiHaptic.Press); onClick() },
        shapes = ListItemDefaults.segmentedShapes(0, 1),
        colors = segmentedColors(),
        leadingContent = { Icon(painterResource(AppIcons.Transcript), contentDescription = null) },
        supportingContent = note?.let { { Text(it) } },
        trailingContent = { Icon(painterResource(AppIcons.ChevronRight), contentDescription = null) },
        modifier = modifier,
    ) { Text(title) }
}

@Composable
internal fun PlatformEpisodeHead(parts: EpisodeHeadParts) = EpisodeHead(parts)
