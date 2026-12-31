package com.gregmking.modemade.podcasts.feature.home

import com.gregmking.modemade.podcasts.core.ui.MenuAction
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.gregmking.modemade.design.api.rememberAppSearchState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the tabs have in common: their refresh messages, and keeping their place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h915dp-420dpi")
class TabsTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val temp = TemporaryFolder()

    private class Refreshing(r: PodcastRepository, d: DownloadRepository) : RefreshingViewModel(r, d)

    private fun refreshing(): RefreshingViewModel = viewModel(database()) { repository, _, downloads -> Refreshing(repository, downloads) }

    private fun database() =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EarnestDatabase::class.java).allowMainThreadQueries().build()

    private fun <T> viewModel(db: EarnestDatabase, create: (PodcastRepository, SettingsRepository, DownloadRepository) -> T): T {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { temp.root.resolve("s.preferences_pb") }, scope)
        val client = OkHttpClient()
        val downloads = DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, client), settings, scope)
        return create(PodcastRepository(db, client), settings, downloads)
    }

    @Test fun `a refresh problem's message stays for its time, then is done with`() {
        val vm = refreshing()
        val host = SnackbarHostState()
        rule.mainClock.autoAdvance = false
        rule.setContent { CompositionLocalProvider(LocalSnackbarHostState provides host) { RefreshProblems(vm) } }
        rule.mainClock.advanceTimeBy(200)
        vm.problem.value = RefreshProblem.Offline
        rule.mainClock.advanceTimeBy(1_000)
        rule.runOnIdle { assertNotNull(host.currentSnackbarData) }

        rule.runOnIdle { host.currentSnackbarData?.dismiss() }
        rule.mainClock.advanceTimeBy(200)
        rule.runOnIdle {
            assertNull(host.currentSnackbarData)
            assertNull(vm.problem.value)
        }
    }

    @Test fun `a newer refresh problem isn't cleared with the one before it`() {
        val vm = refreshing()
        vm.problem.value = RefreshProblem.Offline
        vm.problemShown(RefreshProblem.SomeFailed)
        assertEquals(RefreshProblem.Offline, vm.problem.value)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun `a tab comes back to its place once its list has loaded`() {
        val list = LazyListState()
        var shown by mutableStateOf(true)
        var loading by mutableStateOf(false)
        rule.setContent {
            val search = rememberAppSearchState(hasLanding = true)
            PodcastsTheme {
                CompositionLocalProvider(LocalAppSearch provides search) {
                    if (shown) TabScaffold(
                        head = TabHead("Shows"), contentPadding = PaddingValues(), onSettings = {},
                        listState = list, loading = loading, empty = if (loading) ({}) else null,
                    ) { items(100) { Text("Show $it") } }
                }
            }
        }
        rule.runOnIdle { list.requestScrollToItem(40) }
        rule.runOnIdle { assertEquals(40, list.firstVisibleItemIndex) }

        rule.runOnIdle { shown = false }
        rule.runOnIdle { loading = true; shown = true }
        rule.runOnIdle { loading = false }
        rule.runOnIdle { assertEquals(40, list.firstVisibleItemIndex) }
    }

    @Test fun `a tab's menu opens when asked, not by itself`() {
        rule.setContent {
            PodcastsTheme { PlatformTabHead(TabHead("Shows", count = "3 shows", menu = TabMenu("Sort", "Sorted by name", listOf(listOf(MenuAction(R.string.refresh, null) {})))), null) }
        }
        rule.onNodeWithText("Check for new episodes").assertDoesNotExist()
        rule.onNode(hasClickAction()).performClick()
        rule.onNodeWithText("Check for new episodes").assertExists()
    }

    @Test fun `New opens on what you haven't played, and says so when that is nothing`() {
        val db = database()
        runBlocking {
            val now = System.currentTimeMillis()
            val show = db.shows().insert(ShowEntity(
                feedUrl = "https://example.com/feed", title = "Field Notes", author = null, description = null, imageUrl = null, link = null,
                categories = "", followed = true, followedAt = now, etag = null, lastModified = null, refreshedAt = now,
            ))
            fun episode(title: String, played: Boolean, age: Long) = EpisodeEntity(
                showId = show, guid = title, title = title, description = null, publishedAt = now - age, durationMs = 60_000, audioUrl = "https://example.com/$title.mp3",
                audioType = null, audioBytes = null, imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null, isNew = true, played = played,
            )
            db.episodes().insert(listOf(episode("Heard", played = true, age = 1_000), episode("Unheard", played = false, age = 2_000)))
        }
        val vm = viewModel(db, ::NewViewModel)
        fun shown(filter: NewFilter, vararg titles: String) {
            rule.waitUntil(5_000) { rule.waitForIdle(); vm.state.value?.let { s -> s.filter == filter && s.episodes.map { it.episode.title } == titles.toList() } == true }
            rule.waitForIdle()
        }
        val none = ApplicationProvider.getApplicationContext<Context>().getString(R.string.up_to_date)
        rule.setContent {
            val search = rememberAppSearchState(hasLanding = true)
            val host = remember { SnackbarHostState() }
            PodcastsTheme { CompositionLocalProvider(LocalAppSearch provides search, LocalSnackbarHostState provides host) { NewTab(PaddingValues(), {}, {}, {}, vm = vm) } }
        }
        shown(NewFilter.Unplayed, "Unheard")
        rule.onNodeWithText(none).assertDoesNotExist()

        runBlocking { db.episodes().run { update(withShowNow(listOf(1L, 2L)).map { it.episode.copy(played = true) }) } }
        shown(NewFilter.Unplayed)
        rule.onNodeWithText(none).assertExists()

        vm.setFilter(NewFilter.All)
        shown(NewFilter.All, "Heard", "Unheard")
        rule.onNodeWithText(none).assertDoesNotExist()
    }
}
