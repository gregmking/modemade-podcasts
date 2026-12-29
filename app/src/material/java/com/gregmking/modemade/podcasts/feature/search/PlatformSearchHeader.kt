package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.runtime.Composable

/** The search field, with Settings in it. */
@Composable
internal fun PlatformSearchHeader(onSettings: () -> Unit) = PodcastSearchBar(onSettings)
