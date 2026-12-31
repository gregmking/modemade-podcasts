package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.FillArtwork
import com.gregmking.modemade.podcasts.core.ui.Freshness
import com.gregmking.modemade.podcasts.core.ui.authorIfNotTitle
import com.gregmking.modemade.podcasts.core.ui.freshness
import com.gregmking.modemade.podcasts.data.search.SearchResult

/** Where a list of shows is, which decides how much its rows need to say. */
enum class ShowListPlace {
    /** A short part of Discover. */
    Discover,
    /** Results, or a long list of shows from every category. */
    Mixed,
    /** The page of one category, so a row needn't repeat it. */
    Category,
}

/** What a skin needs to draw one show from a directory. */
@Immutable
internal class ShowRowParts(
    val feedUrl: String,
    val title: String,
    /** Who makes it, unless that's only the name again. */
    val maker: String?,
    val category: String?,
    val episodes: Int?,
    val newest: Freshness?,
    /** Its place in a chart, from 1. */
    val rank: Int?,
    val place: ShowListPlace,
    val followed: Boolean,
    val busy: Boolean,
    val onClick: () -> Unit,
    val onFollow: (Boolean) -> Unit,
    /** Its cover, filling the space it's given. */
    val cover: @Composable (Shape, Modifier) -> Unit,
)

@Composable
internal fun showRowParts(show: SearchResult, shows: FoundShows, place: ShowListPlace, rank: Int? = null): ShowRowParts {
    val haptics = rememberUiHaptics()
    return ShowRowParts(
        feedUrl = show.feedUrl, title = show.title, maker = authorIfNotTitle(show.author, show.title), category = show.category, episodes = show.episodeCount,
        newest = freshness(show.newestAt), rank = rank, place = place,
        followed = shows.isFollowed(show.feedUrl), busy = shows.isBusy(show.feedUrl),
        onClick = { shows.open(show.feedUrl) },
        onFollow = { if (it) haptics(UiHaptic.Like) else haptics(UiHaptic.Select); shows.setFollowed(show.feedUrl, it) },
        cover = { shape, modifier -> ShowCover(show, shows, shape, modifier) },
    )
}

/** One show of a list, the same everywhere: a chart, a category, new and rising shows, and what a search found. */
@Composable
internal fun FoundShowRow(show: SearchResult, index: Int, count: Int, shows: FoundShows, place: ShowListPlace, modifier: Modifier = Modifier, rank: Int? = null) =
    PlatformShowRow(showRowParts(show, shows, place, rank), index, count, modifier)

private sealed interface Cover {
    data object Looking : Cover
    data class Known(val url: String?) : Cover
}

/** A show's cover. One from a chart comes without, so it's looked up; until then its place is a plain tile. */
@Composable
// By show, or a row that gets another one would keep the last one's cover.
private fun ShowCover(show: SearchResult, shows: FoundShows, shape: Shape, modifier: Modifier) = key(show) {
    val cover by produceState(if (show.imageUrl != null || show.appleId == null) Cover.Known(show.imageUrl) else Cover.Looking, show) {
        val id = show.appleId
        if (show.imageUrl == null && id != null) value = Cover.Known(shows.cover(id))
    }
    when (val now = cover) {
        Cover.Looking -> Box(modifier.clip(shape).background(Modemade.tokens.colors.raised))
        is Cover.Known -> FillArtwork(now.url, shape, modifier, title = show.title)
    }
}
