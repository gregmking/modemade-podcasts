package com.gregmking.modemade.podcasts.feature.discover

import com.gregmking.modemade.podcasts.core.ui.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.unit.Dp
import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.LocalDockPadding
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.nothing.NothingLinkRow
import com.gregmking.modemade.design.nothing.NothingSection
import com.gregmking.modemade.design.nothing.NothingTitle
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.podcasts.core.ui.segmentShape
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.Suggestions
import com.gregmking.modemade.podcasts.feature.search.FoundShowRow
import com.gregmking.modemade.podcasts.feature.search.FoundShows
import com.gregmking.modemade.podcasts.feature.search.ShowListPlace
import com.gregmking.modemade.podcasts.feature.search.showRowParts

/** The page's name stays put over the list, as on a page of results. */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun PlatformDiscoverPage(categories: List<CategoryCount>, links: DiscoverLinks, listState: LazyListState, content: LazyListScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    NothingTitle(stringResource(R.string.discover), Modifier.padding(start = PageSide, top = 20.dp, end = PageSide, bottom = 4.dp))
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), listState,
        contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = LocalDockPadding.current + 16.dp), content = content)
}

/** A page that opened from Discover, under its name. */
@Composable
internal fun PlatformListPage(title: String, detail: String?, listState: LazyListState, onBack: () -> Unit, modifier: Modifier, bottom: Dp,
    actions: @Composable RowScope.() -> Unit, content: LazyListScope.() -> Unit) = PlatformPage(title, detail, large = true, onBack, modifier, actions) {
    LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = bottom), content = content)
}

@Composable
internal fun PlatformSectionTitle(title: String) = NothingSection(title)

/** The first five of the chart, and the way to the rest. */
@Composable
internal fun PlatformTopShows(list: List<SearchResult>, country: String, shows: FoundShows, onAll: () -> Unit) =
    ShowCard(stringResource(R.string.top_shows), countryName(country), list.take(5), ranked = true, stringResource(R.string.see_all_count, list.size), shows, onAll)

@Composable
internal fun PlatformRising(list: List<SearchResult>, shows: FoundShows, onAll: () -> Unit) =
    ShowCard(stringResource(R.string.new_and_rising), null, list, ranked = false, stringResource(R.string.see_all), shows, onAll)

@Composable
private fun ShowCard(title: String, end: String?, list: List<SearchResult>, ranked: Boolean, all: String, shows: FoundShows, onAll: () -> Unit) = Column {
    NothingSection(title, end = end)
    val rows = list.size + 1
    list.forEachIndexed { i, show -> FoundShowRow(show, i, rows, shows, ShowListPlace.Discover, rank = if (ranked) i + 1 else null) }
    val label = stringResource(R.string.see_all_of, title)
    NothingLinkRow(all, onAll, Modifier.semantics { contentDescription = label }, shape = segmentShape(rows - 1, rows))
}

/** Three covers across the page. */
@Composable
internal fun PlatformSuggestions(suggestions: Suggestions, shows: FoundShows) = Column {
    NothingSection(stringResource(R.string.because_you_follow, suggestions.because))
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    BoxWithConstraints {
        // Three across a phone, two where the text is very large, and more of the same size on anything wider.
        val scale = LocalDensity.current.fontScale
        val across = ((maxWidth + 8.dp) / (124.dp * scale)).toInt().coerceAtLeast(if (scale < 1.5f) 3 else 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shown = suggestions.shows.take(across)
            shown.forEach { show ->
                val parts = showRowParts(show, shows, ShowListPlace.Discover)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).clickable(enabled = !parts.busy, onClick = parts.onClick).padding(bottom = 4.dp)) {
                    parts.cover(RoundedCornerShape(8.dp), Modifier.fillMaxWidth().aspectRatio(1f))
                    AppStyledText(parts.title, type.supporting, Modifier.padding(top = 8.dp), c.onPage, maxLines = 2)
                    parts.maker?.let { AppStyledText(it, type.caption, color = c.secondaryText, maxLines = 1) }
                }
            }
            repeat(across - shown.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** The two you follow most in are large, with how many. The next few are rows. */
@Composable
internal fun PlatformCategories(categories: List<CategoryCount>, links: DiscoverLinks) = Column {
    NothingSection(stringResource(R.string.categories))
    Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
        categories.take(2).forEach { CategoryCard(it, { links.category(it.category) }, Modifier.weight(1f).fillMaxHeight()) }
    }
    Spacer(Modifier.height(8.dp))
    CategoryRows(categories.drop(2).take(4), links.category, stringResource(R.string.all_categories, categories.size) to links.categories)
}

@Composable
internal fun PlatformAllCategories(categories: List<CategoryCount>, onCategory: (PodcastCategory) -> Unit) = CategoryRows(categories, onCategory, null)

@Composable
private fun CategoryRows(categories: List<CategoryCount>, onCategory: (PodcastCategory) -> Unit, last: Pair<String, () -> Unit>?) =
    Column(verticalArrangement = Arrangement.spacedBy(SegmentGap)) {
        val rows = categories.size + if (last == null) 0 else 1
        categories.forEachIndexed { i, (category) -> NothingLinkRow(stringResource(category.label), { onCategory(category) }, shape = segmentShape(i, rows)) }
        last?.let { (label, onClick) -> NothingLinkRow(label, onClick, shape = segmentShape(rows - 1, rows)) }
    }

@Composable
private fun CategoryCard(item: CategoryCount, onClick: () -> Unit, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(c.row).clickable(role = Role.Button, onClick = onClick).heightIn(min = 112.dp).padding(16.dp),
        Arrangement.SpaceBetween) {
        Icon(painterResource(item.category.icon), contentDescription = null, modifier = Modifier.size(26.dp), tint = c.onSurface)
        Column(Modifier.padding(top = 4.dp)) {
            AppStyledText(stringResource(item.category.label), type.rowTitle, color = c.onSurface)
            if (item.followed > 0) AppStyledText(stringResource(R.string.you_follow_count, item.followed), type.supporting, color = c.secondaryText)
        }
    }
}

/** Whose chart it is, over a category's shows. */
@Composable
internal fun PlatformChartLabel(country: String) = NothingSection(stringResource(R.string.top_shows), end = countryName(country))
