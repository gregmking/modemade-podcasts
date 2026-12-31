package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.design.api.AppSearchPage
import com.gregmking.modemade.design.api.AppSearchState
import com.gregmking.modemade.design.api.LocalDockPadding
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.feature.discover.Discover
import com.gregmking.modemade.podcasts.feature.discover.DiscoverLinks
import com.gregmking.modemade.design.api.AppMessageBar

/**
 * Search, over the whole app. It lands on Discover; the field leads to recent searches and then to results: shows
 * from Podcast Index, and matching episodes from the shows you follow, which are searched without sending anything.
 * A pasted feed address can be added directly. The pages it opens go through [found], [onOpenEpisode] and [links].
 */
@Composable
internal fun PodcastSearch(search: AppSearchState, found: FoundShows, onOpenEpisode: (Long) -> Unit, links: DiscoverLinks, vm: SearchViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val filter by vm.scope.collectAsStateWithLifecycle()
    val recent by vm.recentTerms.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    // Kept here, not in the page, so coming back from a result finds the list where you left it.
    val listState = rememberLazyListState()
    val discoverState = rememberLazyListState()
    var askingAddress by rememberSaveable { mutableStateOf(false) }
    val shows = remember(found, vm, keyboard) { found.opening { keyboard?.hide(); vm.remember() } }

    LaunchedEffect(search.field) {
        var query = search.field.text.toString()
        vm.setQuery(query)
        snapshotFlow { search.field.text.toString() }.collect {
            if (it == query) return@collect
            query = it
            listState.requestScrollToItem(0)
            vm.setQuery(it)
        }
    }

    AppSearchPage(
        state = search,
        hint = stringResource(R.string.search_hint),
        backLabel = stringResource(R.string.back),
        clearLabel = stringResource(R.string.clear),
        onSearch = vm::remember,
        resultCount = (state as? SearchState.Results)?.count,
        landing = { WithMessages { Discover(shows, links, discoverState) } },
    ) {
        WithMessages {
            SearchList(listState) {
                val askAddress = { askingAddress = true }
                if (state == SearchState.Idle) recentSearches(recent, { search.field.setTextAndPlaceCursorAtEnd(it) }, vm::forget, askAddress)
                else searchResults(state, filter, shows, SearchLinks(
                    scope = { listState.requestScrollToItem(0); vm.setScope(it) },
                    episode = { keyboard?.hide(); vm.remember(); onOpenEpisode(it) },
                    categories = { keyboard?.hide(); links.categories() },
                    address = askAddress,
                ))
            }
        }
    }
    if (askingAddress) AddressDialog(open = shows.openAddress, close = { askingAddress = false })
}

@Composable
internal fun SearchList(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize(), state,
    contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = LocalDockPadding.current + 24.dp), content = content,
)

/** Messages from here (Undo) show over the page; the app's own host is underneath it. */
@Composable
private fun WithMessages(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) {
    content()
    AppMessageBar(stringResource(R.string.close), Modifier.align(Alignment.BottomCenter).padding(bottom = LocalDockPadding.current).padding(vertical = 12.dp).widthIn(max = 560.dp))
}
