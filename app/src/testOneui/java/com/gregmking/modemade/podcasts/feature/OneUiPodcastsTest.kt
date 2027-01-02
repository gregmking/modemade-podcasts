package com.gregmking.modemade.podcasts.feature

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.design.api.LocalUiMessages
import com.gregmking.modemade.design.api.ProvideUiHaptics
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.design.api.rememberAppSearchState
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.rememberTapHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.GroupedMenu
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import com.gregmking.modemade.podcasts.core.ui.NowPlaying
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.ai.ChapterModel
import com.gregmking.modemade.podcasts.data.ai.OnDeviceAi
import com.gregmking.modemade.podcasts.data.ai.TranscriptAnalyzer
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.data.downloads.DownloadRepository
import com.gregmking.modemade.podcasts.data.transcript.TranscriptRepository
import com.gregmking.modemade.podcasts.decodeImagesOnAnyComputer
import com.gregmking.modemade.podcasts.feature.home.LocalAppSearch
import com.gregmking.modemade.podcasts.feature.home.NewTab
import com.gregmking.modemade.podcasts.feature.home.NewViewModel
import com.gregmking.modemade.podcasts.feature.home.PlatformYours
import com.gregmking.modemade.podcasts.feature.home.Yours
import com.gregmking.modemade.podcasts.feature.player.NowPlayingScreen
import com.gregmking.modemade.podcasts.feature.player.PlayerViewModel
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptViewModel
import com.gregmking.modemade.podcasts.playback.EpisodeLevels
import com.gregmking.modemade.podcasts.playback.PlayerConnection
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import com.gregmking.modemade.podcasts.transcription.SpeechModels
import com.gregmking.modemade.podcasts.transcription.Transcriptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What only the One UI version does: New by day, and lists that open inside the player. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
class OneUiPodcastsTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val files = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val client = OkHttpClient()
    private lateinit var db: EarnestDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var podcasts: PodcastRepository
    private lateinit var downloads: DownloadRepository
    private lateinit var player: ExoPlayer

    @Before fun setUp() {
        decodeImagesOnAnyComputer(context)
        db = Room.inMemoryDatabaseBuilder(context, EarnestDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { files.root.resolve("settings.preferences_pb") }, scope)
        podcasts = PodcastRepository(db, client)
        downloads = DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, client), settings, scope)
        val now = System.currentTimeMillis()
        val ids = runBlocking {
            val show = db.shows().insert(ShowEntity(feedUrl = "https://example.com/feed", title = "Night Ferry", author = null, description = null, imageUrl = null, link = null,
                categories = "", followed = true, followedAt = now, etag = null, lastModified = null, refreshedAt = now))
            fun episode(title: String, daysAgo: Int, position: Long = 0) = EpisodeEntity(showId = show, guid = title, title = title, description = null, publishedAt = now - daysAgo * 86_400_000L,
                durationMs = 54 * 60_000L, audioUrl = "https://example.com/$title.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null, season = null, number = null, type = null,
                chaptersUrl = null, isNew = true, positionMs = position, lastPlayedAt = now.takeIf { position > 0 })
            db.episodes().insert(listOf(episode("The last crossing", 1, 21 * 60_000L), episode("Fog signals", 0))).also {
                db.chapters().replace(it[0], listOf(ChapterEntity(it[0], 0, "All aboard", null, null), ChapterEntity(it[0], 840_000, "The captain's ledger", null, null)))
            }
        }
        player = ExoPlayer.Builder(context).build()
        fun item(id: Long, title: String) = MediaItem.Builder().setMediaId("$id").setUri("https://example.com/$id.mp3")
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist("Night Ferry").setDurationMs(54 * 60_000L).build()).build()
        player.setMediaItems(listOf(item(ids[0], "The last crossing"), item(ids[1], "Fog signals")))
        player.seekTo(21 * 60_000L)
    }

    @After fun tearDown() {
        player.release()
        scope.cancel()
        db.close()
    }

    private fun showPlayer() {
        val transcripts = TranscriptRepository(db.transcripts(), client)
        val analyzer = TranscriptAnalyzer(podcasts, db.transcripts(), ChapterModel(object : OnDeviceAi() { override suspend fun available() = false }))
        val vm = PlayerViewModel(PlayerConnection(context, MainScope()), podcasts, transcripts, analyzer, settings, downloads, EpisodeLevels())
        val transcriptVm = TranscriptViewModel(transcripts, podcasts, Transcriptions(context), SpeechModels(context, client), settings, analyzer)
        rule.setContent {
            CompositionLocalProvider(LocalUiMessages provides remember { UiMessages() }) {
                PodcastsTheme(ThemeMode.Light) { NowPlayingScreen(player, vm, transcriptVm, onClose = {}, onOpenEpisode = {}, onOpenShow = {}, onScrubbing = {}, covers = false) }
            }
        }
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("More options") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun `New has the episode you left off in under its own day`() {
        val vm = NewViewModel(podcasts, settings, downloads)
        rule.setContent {
            val search = rememberAppSearchState(hasLanding = true)
            PodcastsTheme(ThemeMode.Light) {
                CompositionLocalProvider(LocalAppSearch provides search, LocalNowPlaying provides NowPlaying(null, playing = false)) { NewTab(PaddingValues(), {}, {}, {}, vm = vm) }
            }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("The last crossing").fetchSemanticsNodes().isNotEmpty() }
        fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("Today") < top("Fog signals"))
        assertTrue(top("Fog signals") < top("Yesterday"))
        assertTrue(top("Yesterday") < top("The last crossing"))
        rule.onNodeWithText("33 min left").assertIsDisplayed()
    }

    @Test fun `Up next starts with what's on, and its sign plays it`() {
        showPlayer()
        rule.onNodeWithContentDescription("Up next").performClick()
        rule.onNodeWithText("Night Ferry, 33 min left").assertIsDisplayed()
        rule.onNodeWithText("Night Ferry, 54 min").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("The last crossing").performClick()
        rule.runOnUiThread { assertTrue(player.playWhenReady) }
    }

    @Test @Config(qualifiers = "w320dp-h568dp-mdpi") fun `the lists open on a small phone too`() = listsOpen()

    @Test @Config(qualifiers = "w914dp-h411dp-land-420dpi") fun `the lists open in landscape too`() = listsOpen()

    private fun listsOpen() {
        showPlayer()
        rule.onNodeWithContentDescription("Up next").performClick()
        rule.onNodeWithText("Fog signals").assertIsDisplayed()
    }

    @Test fun `the chapter you're in is marked in the player`() {
        showPlayer()
        rule.onNodeWithContentDescription("Chapters").performClick()
        rule.onNodeWithText("All aboard").assertIsDisplayed()
        rule.onNodeWithText("The captain's ledger").assertIsSelected()
    }

    @Test fun `the page of chapters closes for an episode without any`() {
        showPlayer()
        rule.onNodeWithContentDescription("Chapters").performClick()
        rule.onNodeWithText("All aboard").assertIsDisplayed()
        rule.runOnUiThread { player.seekToNextMediaItem() }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Fog signals").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Chapters").assertDoesNotExist()
    }

    @Test fun `a tap in a menu is felt once`() {
        val felt = mutableListOf<UiHaptic>()
        rule.setContent {
            ProvideUiHaptics({ felt += it }) {
                PodcastsTheme(ThemeMode.Light) {
                    val haptics = rememberTapHaptics()
                    GroupedMenu(expanded = true, onDismissRequest = {}, groups = listOf(listOf(MenuAction(R.string.mark_played, AppIcons.CheckCircle) { haptics(UiHaptic.Select) })))
                }
            }
        }
        rule.onNodeWithText("Mark as played").performClick()
        rule.runOnIdle { assertEquals(listOf(UiHaptic.Select), felt) }
    }

    @Test @Config(qualifiers = "w360dp-h780dp-xhdpi") fun `three cards fit beside each other on a narrow Galaxy`() = cards(beside = true)

    @Test @Config(qualifiers = "w360dp-h780dp-xhdpi", fontScale = 1.2f) fun `cards whose names don't fit go under each other`() = cards(beside = false)

    private fun cards(beside: Boolean) {
        rule.setContent {
            PodcastsTheme(ThemeMode.Light) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { PlatformYours(listOf("Listening", "Saved", "Downloads").map { Yours(AppIcons.Insights, it, null) {} }) }
            }
        }
        val saved = rule.onNodeWithText("Saved").fetchSemanticsNode().boundsInRoot
        val downloads = rule.onNodeWithText("Downloads").fetchSemanticsNode().boundsInRoot
        if (beside) assertEquals(saved.top, downloads.top, 1f) else assertTrue(downloads.top > saved.bottom)
    }

    @Test @Config(fontScale = 2f) fun `every length of the sleep timer can be reached in large text`() {
        showPlayer()
        rule.onNodeWithContentDescription("Sleep timer").performClick()
        for (length in listOf("Off", "15 minutes", "1 hour", "End of chapter", "End of episode")) rule.onNodeWithText(length).performScrollTo().assertIsDisplayed()
    }
}
