package com.gregmking.modemade.podcasts.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppSection
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.LocalDockPadding
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.ui.Icon
import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.Suggestions
import com.gregmking.modemade.podcasts.feature.search.FoundShowRow
import com.gregmking.modemade.podcasts.feature.search.FoundShows
import com.gregmking.modemade.podcasts.feature.search.ShowListPlace
import com.gregmking.modemade.podcasts.feature.search.showRowParts

/** The page's name in the middle, then the categories you follow most in, as ways on. */
@Composable
internal fun PlatformDiscoverPage(categories: List<CategoryCount>, links: DiscoverLinks, listState: LazyListState, content: LazyListScope.() -> Unit) =
    LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = LocalDockPadding.current + 16.dp)) {
        item(key = "name", contentType = "name") {
            AppStyledText(stringResource(R.string.discover), Modemade.tokens.typography.hero, Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 20.dp).semantics { heading() }, align = TextAlign.Center)
        }
        if (categories.isNotEmpty()) item(key = "ways", contentType = "ways") {
            Row(Modifier.bleed(PageSide).horizontalScroll(rememberScrollState()).padding(horizontal = PageSide), Arrangement.spacedBy(8.dp)) {
                categories.take(4).forEach { (category) -> WayChip(stringResource(category.label)) { links.category(category) } }
                WayChip(stringResource(R.string.categories), links.categories)
            }
        }
        content()
    }

@Composable
private fun WayChip(label: String, onClick: () -> Unit) {
    val c = Modemade.tokens.colors
    // Taller to the finger than to the eye.
    Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(vertical = 4.dp).background(c.surface, CircleShape).padding(horizontal = 18.dp, vertical = 8.dp), Alignment.Center) {
        AppStyledText(label, Modemade.tokens.typography.label, color = c.onSurface, maxLines = 1)
    }
}

/** A page that opened from Discover, under its name. */
@Composable
internal fun PlatformListPage(title: String, detail: String?, listState: LazyListState, onBack: () -> Unit, modifier: Modifier, bottom: Dp,
    actions: @Composable RowScope.() -> Unit, content: LazyListScope.() -> Unit) = PlatformPage(title, detail, large = true, onBack, modifier, actions) {
    LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = bottom), content = content)
}

@Composable
internal fun PlatformSectionTitle(title: String) = AppSection(title, Modifier.padding(top = 16.dp))

/** The first five of the chart, and the way to the rest beside its name. */
@Composable
internal fun PlatformTopShows(list: List<SearchResult>, country: String, shows: FoundShows, onAll: () -> Unit) =
    ShowCard(stringResource(R.string.top_shows_in, countryInSentence(country)), list.take(5), ranked = true, shows, onAll)

@Composable
internal fun PlatformRising(list: List<SearchResult>, shows: FoundShows, onAll: () -> Unit) =
    ShowCard(stringResource(R.string.new_and_rising), list, ranked = false, shows, onAll)

@Composable
private fun ShowCard(title: String, list: List<SearchResult>, ranked: Boolean, shows: FoundShows, onAll: () -> Unit) = Column {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        AppSection(title, Modifier.weight(1f))
        val label = stringResource(R.string.see_all_of, title)
        AppButton(stringResource(R.string.see_all), onAll, Modifier.semantics { contentDescription = label }, kind = ButtonKind.Text)
    }
    list.forEachIndexed { i, show -> FoundShowRow(show, i, list.size, shows, ShowListPlace.Discover, rank = if (ranked) i + 1 else null) }
}

/** Covers in a row that goes on past the edge. */
@Composable
internal fun PlatformSuggestions(suggestions: Suggestions, shows: FoundShows) = Column {
    AppSection(stringResource(R.string.because_you_follow, suggestions.because), Modifier.padding(top = 16.dp))
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Row(Modifier.bleed(PageSide).horizontalScroll(rememberScrollState()).padding(horizontal = PageSide + 12.dp, vertical = 2.dp), Arrangement.spacedBy(14.dp)) {
        suggestions.shows.forEach { show ->
            val parts = showRowParts(show, shows, ShowListPlace.Discover)
            Column(Modifier.width(126.dp).clip(RoundedCornerShape(18.dp)).clickable(enabled = !parts.busy, onClick = parts.onClick).padding(bottom = 6.dp)) {
                parts.cover(RoundedCornerShape(18.dp), Modifier.size(126.dp))
                AppStyledText(parts.title, type.label.copy(fontSize = 15.sp), Modifier.padding(top = 8.dp), c.onPage, maxLines = 2)
                parts.maker?.let { AppStyledText(it, type.caption, color = c.secondaryText, maxLines = 1) }
            }
        }
    }
}

/** They stand at the top of the page here. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PlatformCategories(categories: List<CategoryCount>, links: DiscoverLinks) = Unit

@Composable
internal fun PlatformAllCategories(categories: List<CategoryCount>, onCategory: (PodcastCategory) -> Unit) = AppListGroup {
    categories.forEachIndexed { i, (category) ->
        AppListRow(stringResource(category.label), leading = { Icon(painterResource(category.icon), contentDescription = null, modifier = Modifier.size(24.dp)) },
            groupPosition = GroupPosition(i, categories.size), onClick = { onCategory(category) })
    }
}

/** Whose chart it is, over a category's shows. */
@Composable
internal fun PlatformChartLabel(country: String) = AppSection(stringResource(R.string.top_shows_in, countryInSentence(country)))
