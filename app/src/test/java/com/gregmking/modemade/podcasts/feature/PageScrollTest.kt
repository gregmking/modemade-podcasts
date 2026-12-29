package com.gregmking.modemade.podcasts.feature

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import org.robolectric.annotation.GraphicsMode
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import java.io.File
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.core.ui.NowPlaying
import com.gregmking.modemade.podcasts.data.ListenPatterns
import com.gregmking.modemade.podcasts.data.ListeningSummary
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.StatsPeriod
import com.gregmking.modemade.podcasts.data.StatsRange
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ListenTotals
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.db.TopShow
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.feature.home.DownloadsScreen
import com.gregmking.modemade.podcasts.feature.home.DownloadsViewModel
import com.gregmking.modemade.podcasts.feature.home.SavedScreen
import com.gregmking.modemade.podcasts.feature.home.SavedViewModel
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import com.gregmking.modemade.podcasts.feature.player.PlayerActions
import com.gregmking.modemade.podcasts.feature.stats.StatsContent
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as TestConfig

/** Pages with their own header can be dragged to their end, whichever look is on. */
@RunWith(RobolectricTestRunner::class)
@TestConfig(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
class PageScrollTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val temp = TemporaryFolder()

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun yourListening() {
        val shows = List(20) { TopShow("Show $it", 600_000, 2, null, null) }
        val summary = ListeningSummary(
            ListenTotals(sessions = 9, ms = 12_000_000, episodes = 40, shows = 20, trimmedMs = 0, adsSkippedMs = 0),
            shows, ListenPatterns.of(emptyList(), java.time.ZoneOffset.UTC), newShows = 0, range = StatsRange(0, Long.MAX_VALUE),
        )
        rule.setContent {
            PodcastsTheme(ThemeMode.Dark) { StatsContent(StatsPeriod.AllTime, summary, emptyList(), PaddingValues(), {}, {}, {}, {}) }
        }
        fun capture(edge: String) {
            val path = File("build/podcast-renders/${BuildConfig.FLAVOR}", "stats-$edge.png")
            path.parentFile!!.mkdirs()
            val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            path.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
        capture("initial")
        // The Nothing look goes on to its charts.
        dragsTo(if (BuildConfig.FLAVOR == "nothing") "By day" else "Show 19")
        capture("end")
    }

    @Test fun saved() = library { repository, _ ->
        SavedViewModel(repository).also { vm -> show(vm) { SavedScreen(PaddingValues(), {}, {}, vm) } }
    }

    @Test fun downloads() = library { repository, downloads ->
        DownloadsViewModel(repository, downloads).also { vm -> show(vm) { DownloadsScreen(PaddingValues(), {}, {}, vm) } }
    }

    private fun dragsTo(last: String) {
        repeat(12) {
            rule.onRoot().performTouchInput { swipeUp(startY = height * .8f, endY = height * .3f) }
            rule.waitForIdle()
        }
        rule.onNodeWithText(last).assertIsDisplayed()
    }

    private var mounted by mutableStateOf(true)

    private fun show(vm: ViewModel, content: @Composable () -> Unit) {
        val actions = PlayerActions(
            play = { _, _ -> }, togglePause = {}, playNew = {}, playNext = {}, addToUpNext = {}, removeFromUpNext = {},
            setPlayed = { _, _ -> }, openShow = {}, positionOf = { null }, unfollow = {},
        )
        rule.setContent {
            if (mounted) PodcastsTheme {
                CompositionLocalProvider(
                    LocalPlayerActions provides actions, LocalNowPlaying provides NowPlaying(null, playing = false),
                    LocalSnackbarHostState provides remember { SnackbarHostState() }, content = content,
                )
            }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Episode 0").fetchSemanticsNodes().isNotEmpty() }
    }

    /** Thirty episodes, each both saved and downloaded, newest first. */
    private fun library(open: (PodcastRepository, DownloadRepository) -> ViewModel) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val db = Room.inMemoryDatabaseBuilder(context, EarnestDatabase::class.java).allowMainThreadQueries().build()
        var viewModel: Job? = null
        try {
            runBlocking {
                val show = db.shows().insert(
                    ShowEntity(
                        feedUrl = "https://example.com/feed", title = "Paper Trail", author = null, description = null, imageUrl = null, link = null,
                        categories = "", followed = true, followedAt = 1, etag = null, lastModified = null, refreshedAt = 1,
                    ),
                )
                db.episodes().insert(
                    List(30) {
                        EpisodeEntity(
                            showId = show, guid = "$it", title = "Episode $it", description = null, publishedAt = 1_000_000L - it, durationMs = 60_000,
                            audioUrl = "https://example.com/$it.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null, season = null,
                            number = null, type = "full", chaptersUrl = null, savedAt = 1_000_000L - it, downloadedAt = 1_000_000L - it, downloadBytes = 1,
                        )
                    },
                )
            }
            val client = OkHttpClient()
            // Downloads watches its work, and this test's plain Application doesn't set that up.
            if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
            val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { temp.root.resolve("s.preferences_pb") }, scope)
            val vm = open(PodcastRepository(db, client), DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, client), settings, scope))
            viewModel = vm.viewModelScope.coroutineContext.job
            dragsTo("Episode 29")
            rule.runOnIdle { mounted = false }
            rule.waitForIdle()
        } finally {
            val jobs = listOfNotNull(viewModel, scope.coroutineContext.job).onEach { it.cancel() }
            rule.waitUntil(10_000) { jobs.all { it.isCompleted } }
            db.close()
        }
    }
}
