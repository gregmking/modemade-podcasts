package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppLoading
import com.gregmking.modemade.design.api.AppNoResults
import com.gregmking.modemade.design.api.AppStatus
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.StatusKind
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.queryWords
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.feature.episodes.timeLabel
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions

/** Where the results lead. */
internal class SearchLinks(val scope: (SearchScope?) -> Unit, val episode: (Long) -> Unit, val categories: () -> Unit, val address: () -> Unit)

/** What a search found: the show it's surely about, more shows, then your own episodes. */
internal fun LazyListScope.searchResults(state: SearchState, filter: SearchScope?, shows: FoundShows, links: SearchLinks) {
    val feedUrl = (state as? SearchState.Results)?.feedUrl ?: (state as? SearchState.Failed)?.feedUrl
    if (feedUrl == null) item(key = "scope", contentType = "scope") {
        val haptics = rememberUiHaptics()
        PlatformSearchFilters(filter) { haptics(UiHaptic.Select); links.scope(it) }
    } else item(key = "url", contentType = "address") {
        PlatformAddressRow(stringResource(R.string.search_add_by_url), feedUrl, shows.isBusy(feedUrl), { shows.open(feedUrl) }, Modifier)
    }
    when (state) {
        SearchState.Idle -> {}
        SearchState.Loading -> item(key = "loading") {
            AppLoading(stringResource(R.string.searching), Modifier.fillMaxWidth().padding(vertical = 48.dp), scene = EmptyScene.Shows)
        }
        is SearchState.Results -> {
            state.best?.let { best -> item(key = "best", contentType = "best") { BestMatch(best, shows, Modifier.animateItem()) } }
            shows(state.shows, if (state.best == null) R.string.search_filter_shows else R.string.search_more_shows, shows)
            episodes(state.episodes, state.query, links.episode)
            if (state.count == 0 && feedUrl == null) item(key = "none") {
                val address = LabeledAction(stringResource(R.string.search_add_by_address), links.address)
                val whole = Modifier.bleed(PageSide)
                if (state.scope == SearchScope.YourEpisodes) AppNoResults(
                    stringResource(R.string.search_no_episodes, state.query), stringResource(R.string.search_no_episodes_detail),
                    LabeledAction(stringResource(R.string.search_all_shows), { links.scope(null) }), address, whole,
                ) else AppNoResults(
                    stringResource(R.string.search_nothing), stringResource(R.string.search_nothing_detail),
                    LabeledAction(stringResource(R.string.browse_categories), links.categories), address, whole,
                )
            }
        }
        is SearchState.Failed -> {
            if (feedUrl == null) item(key = "failed") {
                AppStatus(StatusKind.Error, stringResource(if (state.reason == SearchState.Reason.NotConfigured) R.string.search_not_configured else R.string.search_failed),
                    action = LabeledAction(stringResource(R.string.search_add_by_address), links.address).takeIf { state.reason == SearchState.Reason.NotConfigured })
            }
            episodes(state.episodes, state.query, links.episode)
        }
    }
}

private fun LazyListScope.shows(list: List<SearchResult>, label: Int, shows: FoundShows) {
    if (list.isEmpty()) return
    item(key = "shows", contentType = "label") { PlatformGroupLabel(stringResource(label), Modifier.animateItem()) }
    itemsIndexed(list, key = { _, show -> "show:" + show.feedUrl }, contentType = { _, _ -> "show" }) { i, show ->
        FoundShowRow(show, i, list.size, shows, ShowListPlace.Mixed, Modifier.animateItem())
    }
}

private fun LazyListScope.episodes(list: List<EpisodeWithShow>, query: String, onOpen: (Long) -> Unit) {
    if (list.isEmpty()) return
    item(key = "episodes", contentType = "label") { PlatformGroupLabel(stringResource(R.string.search_scope_episodes), Modifier.animateItem()) }
    itemsIndexed(list, key = { _, e -> "episode:" + e.episode.id }, contentType = { _, _ -> "episode" }) { i, e ->
        val length = if (e.episode.played) stringResource(R.string.played) else timeLabel(e.episode)
        PlatformEpisodeResult(
            e, if (length.isEmpty()) e.showTitle else stringResource(R.string.two_facts, e.showTitle, length), queryWords(query),
            i, list.size, { onOpen(e.episode.id) }, Modifier.animateItem(),
        )
    }
}

/** The best match, larger: play its newest episode or follow it without leaving. */
@Composable
private fun BestMatch(show: SearchResult, shows: FoundShows, modifier: Modifier) {
    val nowPlaying = LocalNowPlaying.current
    val actions = LocalPlayerActions.current
    val haptics = rememberUiHaptics()
    val latest = shows.latestOf(show.feedUrl)
    val current = latest != null && nowPlaying.isCurrent(latest)
    PlatformBestMatch(showRowParts(show, shows, ShowListPlace.Mixed), current && nowPlaying.playing, {
        haptics(UiHaptic.Press)
        if (current) actions.togglePause() else shows.play(show.feedUrl)
    }, modifier)
}
