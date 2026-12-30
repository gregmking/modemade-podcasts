package com.gregmking.modemade.podcasts.feature.discover

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppLoading
import com.gregmking.modemade.design.api.AppStatus
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.StatusKind
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.PodcastTopic
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.feature.search.FoundShowRow
import com.gregmking.modemade.podcasts.feature.search.FoundShows
import com.gregmking.modemade.podcasts.feature.search.PlatformChoiceChips
import com.gregmking.modemade.podcasts.feature.search.ShowListPlace
import com.gregmking.modemade.podcasts.feature.search.rememberFoundShows

/** How to leave the pages that open from Discover. */
internal class DiscoverPageLinks(val back: () -> Unit, val search: () -> Unit, val show: (Long) -> Unit)

/** What's popular in one category, or in a narrower subject inside it. */
@Composable
internal fun CategoryScreen(category: PodcastCategory, contentPadding: PaddingValues, links: DiscoverPageLinks, vm: ShowListViewModel = hiltViewModel()) {
    var topic by rememberSaveable { mutableStateOf<PodcastTopic?>(null) }
    LaunchedEffect(category, topic) { vm.show(ShowSource.Chart(category, topic)) }
    val shows by vm.shows.collectAsStateWithLifecycle()
    CategoryPage(category, topic, { topic = it }, shows, vm.country, rememberFoundShows(links.show), contentPadding, links, vm::retry)
}

@Composable
internal fun CategoryPage(category: PodcastCategory, topic: PodcastTopic?, onTopic: (PodcastTopic?) -> Unit, list: Section<List<SearchResult>>, country: String,
    shows: FoundShows, contentPadding: PaddingValues, links: DiscoverPageLinks, onRetry: () -> Unit) {
    val haptics = rememberHaptics()
    LinkedPage(stringResource(category.label), contentPadding, links, restart = topic) {
        if (category.topics.isNotEmpty()) item(key = "topics", contentType = "topics") {
            PlatformChoiceChips(stringResource(R.string.search_filter_all), category.topics.map { stringResource(it.label) }, category.topics.indexOf(topic).takeIf { it >= 0 }, { i ->
                haptics.tick()
                onTopic(i?.let(category.topics::get))
            })
        }
        rankedShows(list, { PlatformChartLabel(country) }, shows, ShowListPlace.Category, ranked = true, onRetry)
    }
}

/** All of a list that Discover shows the start of. */
@Composable
internal fun ShowListScreen(source: ShowSource, contentPadding: PaddingValues, links: DiscoverPageLinks, vm: ShowListViewModel = hiltViewModel()) {
    LaunchedEffect(source) { vm.show(source) }
    val list by vm.shows.collectAsStateWithLifecycle()
    ShowListPage(source, list, vm.country, rememberFoundShows(links.show), contentPadding, links, vm::retry)
}

@Composable
internal fun ShowListPage(source: ShowSource, list: Section<List<SearchResult>>, country: String, shows: FoundShows, contentPadding: PaddingValues,
    links: DiscoverPageLinks, onRetry: () -> Unit) {
    val top = source == ShowSource.Top
    LinkedPage(stringResource(if (top) R.string.top_shows else R.string.new_and_rising), contentPadding, links, detail = if (top) countryName(country) else null) {
        rankedShows(list, null, shows, ShowListPlace.Mixed, ranked = top, onRetry)
    }
}

/** Every category there is, by name. */
@Composable
internal fun CategoriesScreen(contentPadding: PaddingValues, links: DiscoverPageLinks, onCategory: (PodcastCategory) -> Unit, vm: ShowListViewModel = hiltViewModel()) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    CategoriesPage(categories, contentPadding, links, onCategory)
}

@Composable
internal fun CategoriesPage(categories: List<CategoryCount>, contentPadding: PaddingValues, links: DiscoverPageLinks, onCategory: (PodcastCategory) -> Unit) {
    val named = categories.map { it to stringResource(it.category.label) }.sortedBy { it.second }.map { it.first }
    LinkedPage(stringResource(R.string.categories), contentPadding, links) {
        item(key = "categories") { PlatformAllCategories(named, onCategory) }
    }
}

/** A titled page that also leads back to the search it came from. */
@Composable
private fun LinkedPage(title: String, contentPadding: PaddingValues, links: DiscoverPageLinks, detail: String? = null, restart: Any? = null, content: LazyListScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    val state = rememberLazyListState()
    var shown by rememberSaveable { mutableStateOf(restart?.toString()) }
    // Another subject starts at its first show, but coming back to the page doesn't.
    LaunchedEffect(restart) { if (shown != restart?.toString()) { shown = restart?.toString(); state.scrollToItem(0) } }
    PlatformPage(
        title, detail, large = true, onBack = links.back,
        modifier = Modifier.padding(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction)),
        actions = { AppIconButton(UiSymbol.Search, stringResource(R.string.search_hint), links.search, filled = true) },
    ) {
        LazyColumn(
            Modifier.fillMaxSize(), state,
            contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = contentPadding.calculateBottomPadding() + 24.dp), content = content,
        )
    }
}

private fun LazyListScope.rankedShows(section: Section<List<SearchResult>>, label: (@Composable () -> Unit)?, shows: FoundShows, place: ShowListPlace, ranked: Boolean, onRetry: () -> Unit) {
    when (section) {
        Section.Loading -> item(key = "loading") {
            AppLoading(stringResource(R.string.loading_shows), Modifier.fillMaxWidth().padding(vertical = 64.dp), scene = EmptyScene.Shows)
        }
        Section.Failed -> item(key = "failed") { LoadFailed(onRetry) }
        is Section.Ready -> if (section.value.isEmpty()) item(key = "empty") {
            AppStatus(StatusKind.Empty, stringResource(R.string.chart_empty_title), detail = stringResource(R.string.chart_empty_message))
        } else {
            if (label != null) item(key = "label", contentType = "label") { label() }
            itemsIndexed(section.value, key = { _, show -> show.feedUrl }, contentType = { _, _ -> "show" }) { i, show ->
                FoundShowRow(show, i, section.value.size, shows, place, Modifier.animateItem(), rank = if (ranked) i + 1 else null)
            }
        }
    }
}
