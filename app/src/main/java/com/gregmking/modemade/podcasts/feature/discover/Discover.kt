package com.gregmking.modemade.podcasts.feature.discover

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.design.api.AppLoading
import com.gregmking.modemade.design.api.AppStatus
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.StatusKind
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.Suggestions
import com.gregmking.modemade.podcasts.feature.search.FoundShows

/** The pages Discover leads to. */
internal class DiscoverLinks(val topShows: () -> Unit, val rising: () -> Unit, val categories: () -> Unit, val category: (PodcastCategory) -> Unit)

/** Everything on Discover. */
internal class DiscoverParts(
    val country: String,
    val top: Section<List<SearchResult>>,
    val suggestions: Section<Suggestions?>,
    val categories: List<CategoryCount>,
    val rising: Section<List<SearchResult>>,
)

/** What to listen to before you know what to search for. */
@Composable
internal fun Discover(shows: FoundShows, links: DiscoverLinks, listState: LazyListState, vm: DiscoverViewModel = hiltViewModel()) {
    LaunchedEffect(vm) { vm.refresh() }
    val top by vm.top.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val rising by vm.rising.collectAsStateWithLifecycle()
    DiscoverPage(DiscoverParts(vm.country, top, suggestions, categories, rising), shows, links, listState, vm::refresh)
}

/** The parts in their order. The skin draws each; one with nothing in it isn't there. */
@Composable
internal fun DiscoverPage(parts: DiscoverParts, shows: FoundShows, links: DiscoverLinks, listState: LazyListState, onRetry: () -> Unit) = PlatformDiscoverPage(parts.categories, links, listState) {
    section("top", R.string.top_shows, parts.top, { it.isEmpty() }, onRetry) { list ->
        PlatformTopShows(list, parts.country, shows, links.topShows)
    }
    // It would only push the rest down while it loads.
    if (parts.suggestions != Section.Loading) section("suggestions", R.string.for_you, parts.suggestions, { it == null }, onRetry) { found ->
        if (found != null) PlatformSuggestions(found, shows)
    }
    if (parts.categories.isNotEmpty()) item(key = "categories", contentType = "categories") { PlatformCategories(parts.categories, links) }
    section("rising", R.string.new_and_rising, parts.rising, { it.isEmpty() }, onRetry) { list ->
        PlatformRising(list.take(RisingShown), shows, links.rising)
    }
}

private fun <T> LazyListScope.section(key: String, title: Int, section: Section<T>, isEmpty: (T) -> Boolean, onRetry: () -> Unit, content: @Composable LazyItemScope.(T) -> Unit) {
    when (section) {
        Section.Loading -> item(key = "$key:loading") {
            PlatformSectionTitle(stringResource(title))
            AppLoading(stringResource(R.string.loading_shows), Modifier.fillMaxWidth().padding(vertical = 32.dp), scene = EmptyScene.Shows)
        }
        Section.Failed -> item(key = "$key:failed") {
            PlatformSectionTitle(stringResource(title))
            LoadFailed(onRetry)
        }
        is Section.Ready -> if (!isEmpty(section.value)) item(key = key, contentType = key) { content(section.value) }
    }
}

@Composable
internal fun LoadFailed(onRetry: () -> Unit) =
    AppStatus(StatusKind.Error, stringResource(R.string.shows_failed), action = LabeledAction(stringResource(R.string.try_again), onRetry))

private const val RisingShown = 3
