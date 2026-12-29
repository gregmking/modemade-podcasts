package com.gregmking.modemade.podcasts.feature

import android.app.Application
import android.graphics.Bitmap
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.decodeImagesOnAnyComputer
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.renderCover
import com.gregmking.modemade.podcasts.containsRenderCover
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import com.gregmking.modemade.podcasts.core.design.page
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.core.ui.NowPlaying
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.ads.AdModel
import com.gregmking.modemade.podcasts.data.ads.AdRepository
import com.gregmking.modemade.podcasts.data.ai.ChapterModel
import com.gregmking.modemade.podcasts.data.ai.OnDeviceAi
import com.gregmking.modemade.podcasts.data.ai.TranscriptAnalyzer
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.data.transcript.TranscriptRepository
import com.gregmking.modemade.podcasts.feature.episode.EpisodeScreen
import com.gregmking.modemade.podcasts.feature.episode.EpisodeViewModel
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import com.gregmking.modemade.podcasts.feature.player.PlayerActions
import com.gregmking.modemade.podcasts.feature.show.ShowScreen
import com.gregmking.modemade.podcasts.feature.show.ShowViewModel
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A show's page and an episode's page, on a database with a weekly show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h1400dp-420dpi")
class PagesTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var db: EarnestDatabase
    private lateinit var repository: PodcastRepository
    private lateinit var ids: List<Long>
    private var show = 0L
    private val done = mutableListOf<String>()
    // The real app's ViewModels come from the Activity/NavBackStackEntry stores. This fixture
    // explicitly owns its models, settings/download scope, and the composition displaying them.
    private val modelStore = ViewModelStore()
    private val models = CopyOnWriteArrayList<Job>()
    private val fixtureScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mounted = mutableStateOf(true)
    private var contentInstalled = false

    private inline fun <reified T : ViewModel> ownedModel(
        key: String, crossinline construct: () -> T,
    ): T = ViewModelProvider.create(modelStore, viewModelFactory {
        initializer<T> { construct().also { models += it.viewModelScope.coroutineContext.job } }
    })[key, T::class]

    private fun settings(context: Context, name: String) = SettingsRepository(
        PreferenceDataStoreFactory.create(scope = fixtureScope) {
            File(context.cacheDir, "$name-${System.nanoTime()}.preferences_pb")
        },
        fixtureScope,
    )

    @Before fun setUp() {
        decodeImagesOnAnyComputer(ApplicationProvider.getApplicationContext())
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), EarnestDatabase::class.java).allowMainThreadQueries().build()
        repository = PodcastRepository(db, OkHttpClient())
        val now = System.currentTimeMillis()
        runBlocking {
            show = db.shows().insert(
                ShowEntity(
                    feedUrl = "https://example.com/feed", title = "Paper Trail", author = "June Ashby", description = "Forgotten diaries, ledgers and letters, read closely.",
                    imageUrl = null, link = null, categories = "History", followed = true, followedAt = 1, etag = null, lastModified = null, refreshedAt = now,
                ),
            )
            ids = db.episodes().insert(
                listOf("The lighthouse keepers' logbooks", "Mapping the old post roads", "A census taker's diary", "Letters never sent", "The ferry ledger").mapIndexed { i, title ->
                    EpisodeEntity(
                        showId = show, guid = title, title = title, description = "<p>One winter, line by line.</p><p>18:40 The storm of January 1881</p>".takeIf { i == 0 },
                        publishedAt = now - i * 7 * 86_400_000L, durationMs = 3_120_000, audioUrl = "https://example.com/$i.mp3", audioType = null, audioBytes = null,
                        imageUrl = null, link = "https://example.com/$i", season = null, number = null, type = "full", chaptersUrl = null,
                        positionMs = if (i == 0) 1_200_000 else 0, played = i == 2,
                    )
                },
            )
            db.chapters().replace(
                ids[0],
                listOf("Cold open" to 0L, "The keeper's ledger" to 252_000L, "Fastnet, winter of 1881" to 1_120_000L, "Afterword" to 2_840_000L)
                    .map { (title, at) -> ChapterEntity(ids[0], at, title, null, null) },
            )
        }
    }

    @After fun tearDown() {
        if (contentInstalled) {
            rule.runOnIdle { mounted.value = false }
            rule.waitForIdle()
        }
        val jobs = models.toList() + fixtureScope.coroutineContext.job
        // Clear the ViewModelStore to retire WhileSubscribed's delayed Room collectors, then
        // await actual completion: cancellation alone doesn't mean an ongoing query is finished.
        if (contentInstalled) rule.runOnIdle { modelStore.clear() } else modelStore.clear()
        fixtureScope.coroutineContext.job.cancel()
        rule.waitUntil(timeoutMillis = 10_000) { jobs.all { it.isCompleted } }
        if (::db.isInitialized) db.close()
    }

    private fun set(loaded: Long? = null, waitFor: String, mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
        val actions = PlayerActions(
            play = { id, at -> done += "play ${ids.indexOf(id)} $at" }, togglePause = { done += "pause" }, playNew = {}, playNext = { done += "next ${ids.indexOf(it)}" },
            addToUpNext = {}, removeFromUpNext = {},
            setPlayed = { _, _ -> }, openShow = {}, positionOf = { id -> 1_300_000L.takeIf { id == loaded } },
            unfollow = { done += "unfollow" },
        )
        contentInstalled = true
        rule.setContent {
            if (mounted.value) PodcastsTheme(mode) {
                CompositionLocalProvider(
                    LocalPlayerActions provides actions,
                    LocalNowPlaying provides NowPlaying(loaded, playing = false),
                    LocalSnackbarHostState provides remember { SnackbarHostState() },
                ) {
                    Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.page) { content() }
                }
            }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText(waitFor).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showPage(id: Long = show, waitFor: String = "Mapping the old post roads", mode: ThemeMode = ThemeMode.System) = set(waitFor = waitFor, mode = mode) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = androidx.compose.runtime.remember {
            val settings = settings(context, "pages-show")
            val downloads = DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, OkHttpClient()), settings, fixtureScope)
            ownedModel("show-$id") { ShowViewModel(id, repository, settings, downloads) }
        }
        ShowScreen(id, PaddingValues(), onBack = {}, onOpenEpisode = {}, vm = vm)
    }

    private fun episodePage(loaded: Long? = null, id: Long = ids[0], waitFor: String = "Afterword", mode: ThemeMode = ThemeMode.System) = set(loaded, waitFor, mode) {
        val vm = androidx.compose.runtime.remember {
            val client = OkHttpClient()
            val transcripts = TranscriptRepository(db.transcripts(), client)
            val context = ApplicationProvider.getApplicationContext<Context>()
            val settings = settings(context, "pages-test")
            val ai = object : OnDeviceAi() { override suspend fun available() = false }
            val ads = AdRepository(db.chapters(), db.transcripts(), db.episodes(), db.ads(), AdModel(ai), settings)
            val analyzer = TranscriptAnalyzer(repository, db.transcripts(), ads, ChapterModel(ai), settings)
            ownedModel("episode-$id") { EpisodeViewModel(id, repository, transcripts, analyzer) }
        }
        EpisodeScreen(id, PaddingValues(), onBack = {}, onOpenShow = { done += "show" }, onOpenTranscript = { _, _ -> done += "transcript" }, vm = vm)
    }

    /** Captures the real folded show screen from actual app ViewModel and Room fixtures. */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w411dp-h914dp-420dpi")
    fun renderActualShowLight() = renderShow(ThemeMode.Light)

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w411dp-h914dp-420dpi")
    fun renderActualShowDark() = renderShow(ThemeMode.Dark)

    private fun renderShow(mode: ThemeMode) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cover = File.createTempFile("synthetic-podcast-cover-", ".png", context.cacheDir)
        try {
            val artwork = renderCover(cover)
            runBlocking { db.shows().update(db.shows().showNow(show)!!.copy(imageUrl = artwork)) }
            showPage(waitFor = "Paper Trail", mode = mode)
            rule.onNodeWithText("Paper Trail").assertIsDisplayed()
            rule.onNodeWithText("Latest").assertIsDisplayed()
            rule.waitUntil(10_000) {
                val present = rule.onRoot().captureToImage().asAndroidBitmap().containsRenderCover(.45f, .04f, 1f, .3f)
                if (!present) Thread.sleep(80)
                present
            }
            val output = File("build/podcast-renders/${BuildConfig.FLAVOR}", "show-${mode.name.lowercase()}.png")
            output.parentFile!!.mkdirs()
            rule.waitForIdle()
            val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            assertTrue(bitmap.width > 0 && bitmap.height > 0)
            output.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            cover.delete()
        }
    }

    @Test fun `a show says how often it comes out, and plays its latest`() {
        showPage()
        rule.onNodeWithText("Following").assertIsDisplayed()
        rule.onNodeWithText("Latest").performClick()
        assertEquals(listOf("play 0 null"), done)
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("About this show").performScrollTo().performClick()
        rule.onNodeWithText("History · Weekly · 5 episodes").assertIsDisplayed()
    }

    @Test fun `Following goes through the unfollow that can be undone`() {
        showPage()
        rule.onNodeWithText("Following").performClick()
        assertEquals(listOf("unfollow"), done)
    }

    @Test fun `a show that's gone says so`() = showPage(id = 999, waitFor = "Couldn’t find this show")

    @Test fun `an episode that's gone says so`() = episodePage(id = 999, waitFor = "Couldn’t find this episode")

    @Test fun `hiding played episodes takes them out of the list`() {
        showPage()
        rule.onNodeWithText("A census taker's diary").assertIsDisplayed()
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Hide played").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("A census taker's diary").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("The ferry ledger").performScrollTo().assertIsDisplayed()
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w411dp-h914dp-420dpi")
    fun renderDarkEpisodeWithNotes() {
        episodePage(mode = ThemeMode.Dark)
        rule.waitUntil(5_000) { rule.onAllNodesWithText("June Ashby", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Today · 52 min · 32 min left").assertIsDisplayed()
        val path = File("build/podcast-renders/${BuildConfig.FLAVOR}", "episode-dark.png")
        path.parentFile!!.mkdirs()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        path.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun `an episode names its show and who makes it, and its times play from there`() {
        episodePage()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("June Ashby", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Today · 52 min · 32 min left").assertIsDisplayed()
        rule.onNode(hasText("18:40 The storm", substring = true)).performFirstLinkClick()
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Play next").performClick()
        assertEquals(listOf("play 0 1120000", "next 0"), done)
    }

    @Test fun `the chapter you're in is marked`() {
        episodePage(loaded = ids[0])
        rule.onNodeWithText("Fastnet, winter of 1881").assertIsSelected()
        rule.onNodeWithText("Today · 52 min · 30 min left").assertIsDisplayed()
    }
}
