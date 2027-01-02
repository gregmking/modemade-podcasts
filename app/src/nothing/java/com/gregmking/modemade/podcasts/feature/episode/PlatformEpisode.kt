package com.gregmking.modemade.podcasts.feature.episode

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Icon

/** The way to an episode's transcript. [note] says where it is from. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformTranscriptRow(title: String, note: String?, modifier: Modifier, download: EpisodeDownload?, onClick: () -> Unit) = AppListRow(
    title, modifier, subtitle = note, onClick = onClick,
    leading = { Icon(painterResource(AppIcons.Transcript), contentDescription = null) },
    trailing = { Icon(painterResource(AppIcons.ChevronRight), contentDescription = null, tint = Modemade.tokens.colors.secondaryText) },
)

@Composable
internal fun PlatformEpisodeHead(parts: EpisodeHeadParts) = EpisodeHead(parts)
