package com.gregmking.modemade.podcasts.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import com.gregmking.modemade.design.api.bleed
import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import com.gregmking.modemade.podcasts.feature.search.UnderField
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.gregmking.modemade.design.api.LocalDockPadding
import com.gregmking.modemade.design.material.LobedShape
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.FilledTonalButton
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.Suggestions
import com.gregmking.modemade.podcasts.feature.search.FollowToggle
import com.gregmking.modemade.podcasts.feature.search.FoundShowRow
import com.gregmking.modemade.podcasts.feature.search.FoundShows
import com.gregmking.modemade.podcasts.feature.search.PlatformGroupLabel
import com.gregmking.modemade.podcasts.feature.search.ShowListPlace
import com.gregmking.modemade.podcasts.feature.search.showRowParts
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop

/** The page's name is large and scrolls away with the rest. */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun PlatformDiscoverPage(categories: List<CategoryCount>, links: DiscoverLinks, listState: LazyListState, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize(), listState,
    contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = LocalDockPadding.current + 40.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
) {
    item(key = "title", contentType = "title") {
        // The first section follows closer than the others do.
        Text(stringResource(R.string.discover), Modifier.tighter(10).padding(start = 8.dp, top = UnderField + 20.dp, end = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    }
    content()
}

/** A page that opened from Discover. Its name is large at the start of the list, and in the bar once that has scrolled away. */
@Composable
internal fun PlatformListPage(title: String, detail: String?, listState: LazyListState, onBack: () -> Unit, modifier: Modifier, bottom: Dp,
    actions: @Composable RowScope.() -> Unit, content: LazyListScope.() -> Unit) {
    val scrolled by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    PlatformPage(if (scrolled) title else "", null, large = false, onBack, modifier, actions) {
        LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 720.dp), listState, contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = bottom)) {
            item(key = "title", contentType = "title") {
                Column(Modifier.padding(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 16.dp)) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                    detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp)) }
                }
            }
            content()
        }
    }
}

/** Takes [less] dp less room at its end, so that what follows moves up. */
private fun Modifier.tighter(less: Int) = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    layout(placed.width, (placed.height - less.dp.roundToPx()).coerceAtLeast(0)) { placed.place(0, 0) }
}

@Composable
internal fun PlatformSectionTitle(title: String) = SectionHeader(title)

@Composable
private fun SectionHeader(title: String, detail: String? = null, onAll: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(title, style = type.titleLarge.copy(letterSpacing = 0.sp))
            detail?.let { Text(it, color = c.onSurfaceVariant, style = type.bodyMedium.copy(letterSpacing = 0.sp)) }
        }
        if (onAll != null) {
            val label = stringResource(R.string.see_all_of, title)
            Row(Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onAll).semantics { contentDescription = label }.heightIn(min = 48.dp),
                Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                Text(stringResource(R.string.see_all), color = c.primary, style = type.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp))
                Icon(painterResource(AppIcons.ChevronRight), contentDescription = null, modifier = Modifier.size(20.dp), tint = c.primary)
            }
        }
    }
}

/** The start of the chart as covers to leaf through: the one in front is large, and named below. */
@Composable
internal fun PlatformTopShows(list: List<SearchResult>, country: String, shows: FoundShows, onAll: () -> Unit) = Column {
    SectionHeader(stringResource(R.string.top_shows), countryName(country), onAll)
    val shown = remember(list) { list.take(DiscoverViewModel.TopShown) }
    val pager = rememberPagerState { shown.size }
    val haptics = rememberUiHaptics()
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { haptics(UiHaptic.Select) } }
    BoxWithConstraints(Modifier.padding(top = 8.dp).bleed(PageSide).fillMaxWidth()) {
        HorizontalPager(
            pager, Modifier.fillMaxWidth().height(Lead),
            // Room for the last one to come to the front as well.
            contentPadding = PaddingValues(start = PageSide, end = (maxWidth - PageSide - Lead - Gap).coerceAtLeast(PageSide)),
            pageSize = PageSize.Fixed(Lead + Gap), beyondViewportPageCount = shown.size, key = { shown[it].feedUrl },
        ) { page ->
            val show = shown[page]
            val parts = showRowParts(show, shows, ShowListPlace.Discover)
            val label = listOfNotNull(stringResource(R.string.ranked_show, page + 1, show.title), parts.maker).joinToString()
            Box(Modifier.fillMaxWidth().height(Lead), Alignment.CenterStart) {
                Box(Modifier.carouselPlace(pager, page).clip(RoundedCornerShape(28.dp)).clickable(enabled = !parts.busy, onClick = parts.onClick)
                    .semantics { contentDescription = label }, Alignment.Center) {
                    // The picture keeps its size, and a narrow place shows its middle.
                    parts.cover(RectangleShape, Modifier.requiredSize(Lead))
                }
            }
        }
    }
    val front = pager.currentPage.coerceIn(shown.indices)
    val parts = showRowParts(shown[front], shows, ShowListPlace.Discover)
    Row(Modifier.fillMaxWidth().tighter(4).padding(start = 8.dp, top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val c = MaterialTheme.colorScheme
        val type = MaterialTheme.typography
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ranked_show, front + 1, parts.title), maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = type.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp))
            val facts = listOfNotNull(parts.maker, parts.category?.let(::inSentence))
            if (facts.isNotEmpty()) Text(if (facts.size == 2) stringResource(R.string.two_facts, facts[0], facts[1]) else facts[0], color = c.onSurfaceVariant,
                style = type.bodyMedium.copy(letterSpacing = 0.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        FollowToggle(parts)
    }
}

/** A category's name after something else: "fiction", but "TV & film". */
private fun inSentence(name: String): String = name.split(' ').joinToString(" ") { word -> if (word.length > 1 && word.all(Char::isUpperCase)) word else word.lowercase() }

/** Where a cover is and how wide, by how far it is from the front: large, then narrow, then narrower ones to the edge. */
private fun Modifier.carouselPlace(pager: PagerState, page: Int) = layout { measurable, constraints ->
    val from = page - pager.currentPage - pager.currentPageOffsetFraction
    val lead = Lead.toPx(); val next = 92.dp.toPx(); val far = 60.dp.toPx(); val gap = Gap.toPx()
    val width = when {
        from <= 0f -> lead
        from <= 1f -> lerp(lead, next, from)
        from <= 2f -> lerp(next, far, from - 1f)
        else -> far
    }
    val x = when {
        from <= 0f -> from * (lead + gap)
        from <= 1f -> from * (lead + gap)
        from <= 2f -> lead + gap + (from - 1f) * (next + gap)
        else -> lead + next + 2 * gap + (from - 2f) * (far + gap)
    }
    val placed = measurable.measure(Constraints.fixed(width.roundToInt(), lead.roundToInt()))
    layout(constraints.maxWidth, placed.height) { placed.placeRelative((x - from * (lead + gap)).roundToInt(), 0) }
}

private val Lead = 246.dp
private val Gap = 8.dp

@Composable
internal fun PlatformSuggestions(suggestions: Suggestions, shows: FoundShows) = Column {
    SectionHeader(stringResource(R.string.because_you_follow, suggestions.because))
    LazyRow(Modifier.padding(top = 8.dp).bleed(PageSide), contentPadding = PaddingValues(horizontal = PageSide), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(suggestions.shows, key = { it.feedUrl }) { show ->
            val parts = showRowParts(show, shows, ShowListPlace.Discover)
            Column(Modifier.width(136.dp).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).clickable(enabled = !parts.busy, onClick = parts.onClick)) {
                val type = MaterialTheme.typography
                parts.cover(RoundedCornerShape(20.dp), Modifier.size(136.dp))
                Text(parts.title, Modifier.padding(top = 8.dp), style = type.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                parts.maker?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = type.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
internal fun PlatformCategories(categories: List<CategoryCount>, links: DiscoverLinks) = Column {
    SectionHeader(stringResource(R.string.categories))
    CategoryTiles(categories.take(8).map { it.category }, links.category, Modifier.padding(top = 8.dp))
    FilledTonalButton(links.categories, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
        colors = ButtonDefaults.filledTonalButtonColors()) {
        Text(stringResource(R.string.all_categories, categories.size), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp))
    }
}

@Composable
internal fun PlatformAllCategories(categories: List<CategoryCount>, onCategory: (PodcastCategory) -> Unit) =
    CategoryTiles(categories.map { it.category }, onCategory, Modifier)

@Composable
private fun CategoryTiles(categories: List<PodcastCategory>, onCategory: (PodcastCategory) -> Unit, modifier: Modifier) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier) {
        // As many as leave the longest word room beside the picture.
        val columns = ((maxWidth + 8.dp) / (74.dp + 92.dp * scale)).toInt().coerceIn(1, 6)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { CategoryTile(it, { onCategory(it) }, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A name, and what it's about on a soft shape in the corner. Shape and color are the category's own. */
@Composable
private fun CategoryTile(category: PodcastCategory, onClick: () -> Unit, modifier: Modifier) {
    val look = category.look
    val (fill, ink) = look.tone.colors(MaterialTheme.colorScheme)
    Surface(onClick, modifier.semantics { role = Role.Button }, shape = RoundedCornerShape(24.dp), color = fill, contentColor = ink) {
        Box(Modifier.heightIn(min = 88.dp)) {
            Box(Modifier.align(Alignment.TopEnd).offset(10.dp, (-8).dp).size(82.dp).background(ink.copy(alpha = 0.14f), look.shape)) {
                Icon(painterResource(category.icon), contentDescription = null, modifier = Modifier.padding(start = 26.dp, top = 26.dp).size(30.dp))
            }
            Text(stringResource(category.label), Modifier.align(Alignment.BottomStart).padding(start = 16.dp, top = 14.dp, end = 50.dp, bottom = 14.dp).widthIn(max = 200.dp),
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp))
        }
    }
}

private enum class Tone {
    Primary, Secondary, Tertiary;

    fun colors(c: ColorScheme): Pair<Color, Color> = when (this) {
        Primary -> c.primaryContainer to c.onPrimaryContainer
        Secondary -> c.secondaryContainer to c.onSecondaryContainer
        Tertiary -> c.tertiaryContainer to c.onTertiaryContainer
    }
}

private class Look(val tone: Tone, val shape: LobedShape)

private val Four = LobedShape(4, 0.161f)
private val Five = LobedShape(5, 0.125f)
private val Six = LobedShape(6, 0.12f)
private val Eight = LobedShape(8, 0.081f)
private val Ten = LobedShape(10, 0.054f)

private val PodcastCategory.look: Look
    get() = Looks.getValue(this)

private val Looks: Map<PodcastCategory, Look> = PodcastCategory.entries.associateWith {
    when (it) {
        PodcastCategory.Arts -> Look(Tone.Tertiary, Five)
        PodcastCategory.Business -> Look(Tone.Primary, Six)
        PodcastCategory.Comedy -> Look(Tone.Secondary, Ten)
        PodcastCategory.Education -> Look(Tone.Tertiary, Eight)
        PodcastCategory.Fiction -> Look(Tone.Primary, Five)
        PodcastCategory.Government -> Look(Tone.Secondary, Six)
        PodcastCategory.HealthFitness -> Look(Tone.Tertiary, Ten)
        PodcastCategory.History -> Look(Tone.Secondary, Four)
        PodcastCategory.KidsFamily -> Look(Tone.Primary, Ten)
        PodcastCategory.Leisure -> Look(Tone.Tertiary, Four)
        PodcastCategory.Music -> Look(Tone.Secondary, Eight)
        PodcastCategory.News -> Look(Tone.Tertiary, Six)
        PodcastCategory.ReligionSpirituality -> Look(Tone.Secondary, Five)
        PodcastCategory.Science -> Look(Tone.Primary, Eight)
        PodcastCategory.SocietyCulture -> Look(Tone.Primary, Four)
        PodcastCategory.Sports -> Look(Tone.Tertiary, Eight)
        PodcastCategory.TVFilm -> Look(Tone.Secondary, Ten)
        PodcastCategory.Technology -> Look(Tone.Primary, Six)
        PodcastCategory.TrueCrime -> Look(Tone.Tertiary, Five)
    }
}

@Composable
internal fun PlatformRising(list: List<SearchResult>, shows: FoundShows, onAll: () -> Unit) = Column {
    SectionHeader(stringResource(R.string.new_and_rising), onAll = onAll)
    Spacer(Modifier.height(8.dp))
    list.forEachIndexed { i, show -> FoundShowRow(show, i, list.size, shows, ShowListPlace.Discover) }
}

/** Whose chart it is, over a category's shows. */
@Composable
internal fun PlatformChartLabel(country: String) = PlatformGroupLabel(stringResource(R.string.top_shows_in, countryInSentence(country)), Modifier.padding(bottom = 2.dp))
