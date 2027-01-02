package com.gregmking.modemade.podcasts.feature.discover

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.gregmking.modemade.design.api.AppSearchField
import com.gregmking.modemade.design.api.AppSearchPage
import com.gregmking.modemade.design.api.AppSearchState
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.rememberAppSearchState
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.search.CategoryCount
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import com.gregmking.modemade.podcasts.data.search.PodcastTopic
import com.gregmking.modemade.podcasts.data.search.SearchResult
import com.gregmking.modemade.podcasts.data.search.Suggestions
import com.gregmking.modemade.podcasts.data.search.feedKey
import com.gregmking.modemade.podcasts.data.ShowLookup
import com.gregmking.modemade.podcasts.data.db.ShowIds
import com.gregmking.modemade.podcasts.feature.search.FoundShows
import com.gregmking.modemade.podcasts.feature.search.SearchLinks
import com.gregmking.modemade.podcasts.feature.search.SearchList
import com.gregmking.modemade.podcasts.feature.search.SearchState
import com.gregmking.modemade.podcasts.feature.search.recentSearches
import com.gregmking.modemade.podcasts.feature.search.searchResults
import com.gregmking.modemade.podcasts.savePicture
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The five pages of search and Discover with the made-up shows of their design, as each skin draws them. Nothing here reaches the network. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
class SearchPagesTest {
    @get:Rule val rule = createComposeRule()

    private val done = mutableListOf<String>()
    private var followed by mutableStateOf(setOf("Paper Trail", "First Light"))
    private var busy by mutableStateOf(emptySet<String>())
    private var topic by mutableStateOf<PodcastTopic?>(null)
    private lateinit var search: AppSearchState

    private fun url(title: String) = "https://example.invalid/" + title.replace(' ', '-')
    private fun keys(titles: Set<String>) = titles.map { feedKey(url(it)) }
    private fun daysAgo(days: Long) = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days)
    private fun show(title: String, maker: String, days: Long = 0, category: String = "Science", episodes: Int = 40) =
        SearchResult(url(title), title, maker, null, category, episodes, daysAgo(days))

    private val top = listOf(show("Night Ferry", "Harbor Audio", category = "Fiction"), show("Paper Trail", "June Ashby"), show("The Open File", "Mara Voss"),
        show("Small Hours", "Theo Lane"), show("First Light", "Samir Rao")) + (6..50).map { show("Show $it", "Maker $it") }
    private val science = listOf(show("First Light", "Samir Rao"), show("Bench Notes", "Ines Duarte", 1), show("Tidal Atlas", "Morgan Reed", 3), show("Slow Orbit", "Kit Mercer", 4),
        show("Bone and Stone", "Lena Ortiz", 8), show("Rootstock", "Avery Cole", 9), show("Deep Field", "Kit Mercer", 5))
    private val counts = listOf(PodcastCategory.Science to 3, PodcastCategory.History to 2, PodcastCategory.News to 0, PodcastCategory.Comedy to 0, PodcastCategory.TrueCrime to 0,
        PodcastCategory.SocietyCulture to 0, PodcastCategory.Business to 0, PodcastCategory.Sports to 0).let { first ->
        (first + (PodcastCategory.entries - first.map { it.first }.toSet()).map { it to 0 }).map { CategoryCount(it.first, it.second) }
    }
    private val discover = DiscoverParts(
        "US", Section.Ready(top),
        Section.Ready(Suggestions("Field Notes", PodcastCategory.Science, listOf(show("Rootstock", "Avery Cole"), show("Tidal Atlas", "Morgan Reed"), show("Bone and Stone", "Lena Ortiz")))),
        counts,
        Section.Ready(listOf(show("The Ledger", "Northside Radio", 0, "Business"), show("Deep Field", "Kit Mercer", 5, "Astronomy"), show("Slow Orbit", "Kit Mercer", 4, "Astronomy"))),
    )

    private fun episode(id: Long, title: String, show: String, minutes: Long) = EpisodeWithShow(
        EpisodeEntity(id = id, showId = id, guid = "$id", title = title, description = null, publishedAt = 1, durationMs = TimeUnit.MINUTES.toMillis(minutes),
            audioUrl = "https://example.invalid/$id.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null),
        show, null,
    )
    private val found = SearchState.Results(
        "harbor", show("Harbor Lights", "Dana Quill", 1, episodes = 312),
        listOf(show("Safe Harbor", "Civic Desk", 0, "News"), show("The Harbormaster", "Old Pier Stories", 8, "History"), show("Harbor Beat", "Pilar Moss", 800, "Music")),
        listOf(episode(1, "The harbor pilot's logbook", "Paper Trail", 52), episode(2, "Winter birds of the harbor", "Field Notes", 36)), null, null,
    )

    private val shows get() = FoundShows(
        mutableStateOf(ShowLookup(followed.mapIndexed { i, title -> ShowIds(i.toLong(), url(title), null, title, null, null, false, true) })), mutableStateOf(emptyMap()), mutableStateOf(keys(busy).toSet()), mutableStateOf(emptyMap()), { null }, { done += "open ${it.feedUrl}" }, { done += "play ${it.feedUrl}" },
        { show, follow -> done += (if (follow) "follow " else "unfollow ") + show.feedUrl }, { done += "open $it" },
    )
    private val links = DiscoverLinks({ done += "top" }, { done += "rising" }, { done += "categories" }, { done += "category $it" })
    private val pageLinks = DiscoverPageLinks({ done += "back" }, { done += "search" })

    private fun content(mode: ThemeMode = ThemeMode.Light, rtl: Boolean = false, page: @Composable () -> Unit) = rule.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            PodcastsTheme(mode) { AppSurface(Modifier.fillMaxSize(), SurfaceTone.Page) { page() } }
        }
    }

    /** In the search window, on Discover or with [state] as what was found. */
    private fun searchPage(state: SearchState?, mode: ThemeMode = ThemeMode.Light, query: String = "", rtl: Boolean = false, parts: DiscoverParts = discover) {
        content(mode, rtl) {
            search = rememberAppSearchState(hasLanding = true)
            // The page takes the height of its field from the one it opened from.
            AppSearchField(search, "Search podcasts")
            AppSearchPage(search, "Search podcasts", "Back", "Clear", {}, (state as? SearchState.Results)?.count,
                landing = { DiscoverPage(parts, shows, links, rememberLazyListState()) { done += "retry" } }) {
                SearchList {
                    if (state == null || state == SearchState.Idle) recentSearches(listOf("harbor", "field recording", "slow news", "paper trail"), { done += "again $it" }, { done += "forget $it" }) { done += "address" }
                    else searchResults(state, null, shows, SearchLinks({ done += "scope $it" }, { done += "episode $it" }, { done += "categories" }, { done += "address" }))
                }
            }
        }
        rule.runOnIdle {
            if (state == null) search.open() else {
                search.field.setTextAndPlaceCursorAtEnd(query)
                search.show()
            }
        }
        rule.waitForIdle()
    }

    private fun category(mode: ThemeMode = ThemeMode.Light, rtl: Boolean = false) = content(mode, rtl) {
        CategoryPage(PodcastCategory.Science, topic, { topic = it }, Section.Ready(science), "US", shows, PaddingValues(), pageLinks) {}
    }

    private fun window() = rule.onNode(isDialog())
    private val ThemeMode.word get() = name.lowercase()
    private fun scrollTo(matcher: SemanticsMatcher) {
        rule.onAllNodes(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))[0].performScrollToNode(matcher)
    }

    @Test @Config(qualifiers = "w390dp-h1692dp-xhdpi") fun discoverLight() { searchPage(null); window().savePicture("discover-light") }
    @Test @Config(qualifiers = "w390dp-h1692dp-xhdpi") fun discoverDark() { searchPage(null, ThemeMode.Dark); window().savePicture("discover-dark") }
    @Test fun searchLight() { searchPage(SearchState.Idle); window().savePicture("search-light") }
    @Test fun searchDark() { searchPage(SearchState.Idle, ThemeMode.Dark); window().savePicture("search-dark") }
    @Test @Config(qualifiers = "w390dp-h935dp-xhdpi") fun resultsLight() { searchPage(found, query = "harbor"); window().savePicture("results-light") }
    @Test @Config(qualifiers = "w390dp-h935dp-xhdpi") fun resultsDark() { searchPage(found, ThemeMode.Dark, "harbor"); window().savePicture("results-dark") }
    @Test fun nothingFoundLight() { searchPage(nothing, query = "harbr lites"); window().savePicture("nothing-found-light") }
    @Test fun nothingFoundDark() { searchPage(nothing, ThemeMode.Dark, "harbr lites"); window().savePicture("nothing-found-dark") }
    @Test @Config(qualifiers = "w390dp-h894dp-xhdpi") fun categoryLight() { category(); rule.onNode(isRoot()).savePicture("category-light") }
    @Test @Config(qualifiers = "w390dp-h894dp-xhdpi") fun categoryDark() { category(ThemeMode.Dark); rule.onNode(isRoot()).savePicture("category-dark") }

    @Test @Config(qualifiers = "w390dp-h2600dp-xhdpi", fontScale = 2f) fun discoverLarge() { searchPage(null); window().savePicture("discover-large") }
    @Test @Config(qualifiers = "w390dp-h1692dp-xhdpi") fun discoverRtl() { searchPage(null, rtl = true); window().savePicture("discover-rtl") }
    @Test @Config(qualifiers = "w840dp-h1200dp-xhdpi") fun discoverWide() { searchPage(null); window().savePicture("discover-wide") }
    @Test @Config(qualifiers = "w390dp-h1500dp-xhdpi", fontScale = 2f) fun resultsLarge() { searchPage(found, query = "harbor"); window().savePicture("results-large") }
    @Test @Config(qualifiers = "w390dp-h1500dp-xhdpi", fontScale = 2f) fun categoryLarge() { category(); rule.onNode(isRoot()).savePicture("category-large") }
    @Test fun categoryRtl() { category(rtl = true); rule.onNode(isRoot()).savePicture("category-rtl") }
    @Test @Config(qualifiers = "w390dp-h1200dp-xhdpi") fun allCategories() {
        content { CategoriesPage(counts, PaddingValues(), pageLinks) { done += "category $it" } }
        rule.onNode(isRoot()).savePicture("categories")
        rule.onNodeWithText("Arts").performClick()
        rule.runOnIdle { assertEquals(listOf("category Arts"), done) }
    }

    private val oneUi = BuildConfig.FLAVOR == "oneui"
    /** The way to every category: One UI has it after the chips at the top. */
    private val allCategories = if (oneUi) hasText("Categories") else hasText("All 19 categories")
    private val nothing = SearchState.Results("harbr lites", null, emptyList(), emptyList(), null, null)

    @Test @Config(qualifiers = "w390dp-h1692dp-xhdpi") fun discoverLeadsWhereItSays() {
        searchPage(null)
        rule.onNodeWithContentDescription(if (oneUi) "See all of Top shows in the United States" else "See all of Top shows").performClick()
        rule.onNodeWithContentDescription("See all of New and rising").performClick()
        rule.onNode(allCategories).performScrollTo().performClick()
        rule.onNodeWithText("Science").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Follow Night Ferry").assertIsOff().performClick()
        rule.onNodeWithText("Tidal Atlas").performClick()
        rule.runOnIdle { assertEquals(listOf("top", "rising", "categories", "category Science", "follow ${url("Night Ferry")}", "open ${url("Tidal Atlas")}"), done) }
    }

    @Test fun onePartFailingLeavesTheRest() {
        searchPage(null, parts = DiscoverParts("US", Section.Failed, Section.Ready(null), counts, Section.Ready(emptyList())))
        rule.onNodeWithText("Top shows", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Try again").performClick()
        rule.runOnIdle { assertEquals(listOf("retry"), done) }
        scrollTo(allCategories)
        rule.onNode(allCategories).assertIsDisplayed()
        rule.onNodeWithText("New and rising").assertDoesNotExist()
    }

    @Test fun recentSearchesCanGoOneAtATime() {
        searchPage(SearchState.Idle)
        rule.onNodeWithContentDescription("Remove slow news").performClick()
        rule.onNodeWithText("harbor").performClick()
        rule.onNodeWithText("Add a show by address").performClick()
        rule.runOnIdle { assertEquals(listOf("forget slow news", "again harbor", "address"), done) }
    }

    @Test @Config(qualifiers = "w390dp-h935dp-xhdpi") fun theBestMatchPlaysWithoutFollowing() {
        searchPage(found, query = "harbor")
        rule.onNodeWithText("Latest").performClick()
        rule.onNodeWithText("Follow").performClick()
        rule.onNodeWithContentDescription("Follow Safe Harbor").performClick()
        rule.onNodeWithText("Safe Harbor").performClick()
        rule.onNodeWithText("The harbor pilot's logbook").performClick()
        val lights = url("Harbor Lights"); val safe = url("Safe Harbor")
        rule.runOnIdle { assertEquals(listOf("play $lights", "follow $lights", "follow $safe", "open $safe", "episode 1"), done) }
    }

    @Test fun nothingFoundOffersAnotherWay() {
        searchPage(nothing, query = "harbr lites")
        scrollTo(hasText("Browse categories"))
        rule.onNodeWithText("Browse categories").performClick()
        scrollTo(hasText("Add a show by address"))
        rule.onNodeWithText("Add a show by address").performClick()
        rule.runOnIdle { assertEquals(listOf("categories", "address"), done) }
    }

    @Test fun aDateWithNothingBeforeItStartsWithACapital() {
        val short = BuildConfig.FLAVOR != "material"
        content { CategoryPage(PodcastCategory.Science, null, {}, Section.Ready(listOf(show("Marketplace", "Marketplace", 1), show("Old Tides", "Old Tides", 1_500))), "US", shows, PaddingValues(), pageLinks) {} }
        rule.onNodeWithText(if (short) "Yesterday" else "New yesterday").assertIsDisplayed()
        rule.onNodeWithText(if (short) "Last in " else "Last episode in ", substring = true).assertIsDisplayed()
    }

    @Test fun aShowBeingReadWaits() {
        busy = setOf("Bench Notes")
        category()
        rule.onNodeWithContentDescription("Following First Light").assertIsOn()
        rule.onNodeWithContentDescription("Follow Bench Notes").assertIsNotEnabled()
        rule.onNodeWithText("Bench Notes").assertIsNotEnabled()
        rule.onNodeWithText("Astronomy").performClick()
        rule.onNodeWithContentDescription("Search podcasts").performClick()
        rule.runOnIdle { assertEquals(PodcastTopic.Astronomy, topic); assertEquals(listOf("search"), done) }
    }
}
