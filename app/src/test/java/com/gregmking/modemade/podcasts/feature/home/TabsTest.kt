package com.gregmking.modemade.podcasts.feature.home

import com.gregmking.modemade.podcasts.core.design.PlatformWays
import org.junit.Assume
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import com.gregmking.modemade.design.api.rememberAppSearchState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import java.util.concurrent.TimeUnit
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
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.design.api.LocalUiMessages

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

    @Test fun `a refresh problem is said once, and its message stays`() {
        val vm = refreshing()
        val messages = UiMessages()
        rule.mainClock.autoAdvance = false
        rule.setContent { CompositionLocalProvider(LocalUiMessages provides messages) { RefreshProblems(vm) } }
        rule.mainClock.advanceTimeBy(200)
        vm.problem.value = RefreshProblem.Offline
        rule.mainClock.advanceTimeBy(1_000)
        rule.runOnIdle {
            assertNull(vm.problem.value)
            assertNotNull(messages.current)
            messages.dismiss()
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.runOnIdle { assertNull(messages.current) }
    }

    @Test fun `a newer refresh problem isn't cleared with the one before it`() {
        val vm = refreshing()
        vm.problem.value = RefreshProblem.Offline
        vm.problemShown(RefreshProblem.SomeFailed)
        assertEquals(RefreshProblem.Offline, vm.problem.value)
    }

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
                    ) { items(200) { Text("Show $it") } }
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
            PodcastsTheme { PlatformTabHead(TabHead("Shows", count = "3 shows", menu = TabMenu("Sort", "Sorted by name", listOf(listOf(MenuAction(R.string.refresh, null) {})), sorts = true)), null) }
        }
        rule.onNodeWithText("Check for new episodes").assertDoesNotExist()
        rule.onNode(hasClickAction()).performClick()
        rule.onNodeWithText("Check for new episodes").assertExists()
    }

    private suspend fun show(db: EarnestDatabase, now: Long): Long = db.shows().insert(ShowEntity(
        feedUrl = "https://example.com/feed", title = "Field Notes", author = null, description = null, imageUrl = null, link = null,
        categories = "", followed = true, followedAt = now, etag = null, lastModified = null, refreshedAt = now,
    ))

    private fun episode(show: Long, title: String, publishedAt: Long, played: Boolean = false, positionMs: Long = 0, lastPlayedAt: Long? = null) = EpisodeEntity(
        showId = show, guid = title, title = title, description = null, publishedAt = publishedAt, durationMs = 60_000, audioUrl = "https://example.com/$title.mp3",
        audioType = null, audioBytes = null, imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null, isNew = true,
        played = played, positionMs = positionMs, lastPlayedAt = lastPlayedAt,
    )

    @Test fun `New opens on what you haven't played, and says so when that is nothing`() {
        val db = database()
        runBlocking {
            val now = System.currentTimeMillis()
            val show = show(db, now)
            db.episodes().insert(listOf(episode(show, "Heard", now - 1_000, played = true), episode(show, "Unheard", now - 2_000)))
        }
        val vm = viewModel(db, ::NewViewModel)
        fun shown(filter: NewFilter, vararg titles: String) {
            rule.waitUntil(5_000) { rule.waitForIdle(); vm.state.value?.let { s -> s.filter == filter && s.episodes.map { it.episode.title } == titles.toList() } == true }
            rule.waitForIdle()
        }
        val none = ApplicationProvider.getApplicationContext<Context>().getString(R.string.up_to_date)
        rule.setContent {
            val search = rememberAppSearchState(hasLanding = true)
            PodcastsTheme { CompositionLocalProvider(LocalAppSearch provides search) { NewTab(PaddingValues(), {}, {}, {}, vm = vm) } }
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

    /** Where New goes by day, the episode you left off in has its place among the others instead. */
    private fun offersUnfinished() = Assume.assumeFalse(PlatformWays.newByDay)

    @Test fun `New still offers the episode you left off in after another is marked as played`() {
        offersUnfinished()
        val db = database()
        val now = System.currentTimeMillis()
        val day = TimeUnit.DAYS.toMillis(1)
        val ids = runBlocking {
            val show = show(db, now)
            db.episodes().insert(listOf(
                episode(show, "Left off", now - 3_000, positionMs = 20_000, lastPlayedAt = now - day),
                episode(show, "Before it", now - 2_000, positionMs = 20_000, lastPlayedAt = now - 2 * day),
                episode(show, "Long ago", now - 1_000, positionMs = 20_000, lastPlayedAt = now - 31 * day),
                episode(show, "Other", now),
            ))
        }
        val vm = viewModel(db, ::NewViewModel)
        fun played(index: Int) = runBlocking { db.episodes().setPlayed(ids[index], true, System.currentTimeMillis()) }
        fun offered(title: String?, vararg rest: String) = rule.waitUntil(5_000) {
            rule.waitForIdle()
            vm.state.value?.let { s -> s.unfinished?.item?.episode?.title == title && s.episodes.map { it.episode.title } == rest.toList() } == true
        }
        rule.setContent { vm.state.collectAsState() }
        offered("Left off", "Other", "Long ago", "Before it")

        played(3)
        offered("Left off", "Long ago", "Before it")

        val before = runBlocking { db.episodes().episodeNow(ids[0])!! }
        played(0)
        offered("Before it", "Long ago")
        runBlocking { db.episodes().setState(before.id, before.played, before.positionMs, before.lastPlayedAt) }
        offered("Left off", "Long ago", "Before it")
        played(0)
        offered("Before it", "Long ago")

        played(1)
        offered(null, "Long ago")
    }
}
