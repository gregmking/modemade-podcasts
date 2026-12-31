package com.gregmking.modemade.podcasts.feature.player

import com.gregmking.modemade.design.api.ProvideUiHaptics
import com.gregmking.modemade.design.api.PaneWindow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.podcasts.decodeImagesOnAnyComputer
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.renderCover
import com.gregmking.modemade.podcasts.containsRenderCover
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.data.ListeningStats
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
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptViewModel
import com.gregmking.modemade.podcasts.playback.Args
import com.gregmking.modemade.podcasts.playback.EpisodeLevels
import com.gregmking.modemade.podcasts.playback.PlayerConnection
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import com.gregmking.modemade.podcasts.transcription.EpisodeAudio
import com.gregmking.modemade.podcasts.transcription.SpeechModels
import com.gregmking.modemade.podcasts.transcription.Transcriptions
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
class NowPlayingScreenTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val files = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: EarnestDatabase
    private lateinit var player: ExoPlayer
    private var closed = false
    private var held = false

    @Before fun setUp() {
        decodeImagesOnAnyComputer(ApplicationProvider.getApplicationContext())
        db = Room.inMemoryDatabaseBuilder(context, EarnestDatabase::class.java).allowMainThreadQueries().build()
        player = ExoPlayer.Builder(context).build()
        val show = runBlocking {
            db.shows().insert(
                ShowEntity(
                    feedUrl = "https://example.com/feed", title = "Field Notes", author = null, description = null, imageUrl = null, link = null,
                    categories = "", followed = true, followedAt = 1, etag = null, lastModified = null, refreshedAt = 1,
                ),
            )
        }
        val id = runBlocking {
            db.episodes().insert(
                listOf(
                    EpisodeEntity(
                        showId = show, guid = "a", title = "The long way to the harbor", description = null, publishedAt = 1, durationMs = 2_400_000,
                        audioUrl = "https://example.com/a.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null,
                        season = null, number = null, type = null, chaptersUrl = null, isNew = true,
                    ),
                ),
            ).single().also { db.chapters().replace(it, listOf(ChapterEntity(it, 0, "Leaving the inland road", null, null))) }
        }
        player.setSeekBackIncrementMs(10_000)
        player.setSeekForwardIncrementMs(30_000)
        player.setMediaItem(
            MediaItem.Builder().setMediaId("$id").setUri("https://example.com/a.mp3").setMediaMetadata(
                MediaMetadata.Builder().setTitle("The long way to the harbor").setArtist("Field Notes").setDurationMs(2_400_000).build(),
            ).build(),
        )
    }

    @After fun tearDown() {
        player.release()
        db.close()
    }

    private val hinge = mutableStateOf<IntRect?>(null)

    private fun show(
        mode: ThemeMode = ThemeMode.System,
        direction: LayoutDirection = LayoutDirection.Ltr,
        feedback: HapticFeedback? = null,
        controls: Player = player,
        fontScale: Float = 1f,
    ) {
        val settings = SettingsRepository(PreferenceDataStoreFactory.create { files.newFile("settings.preferences_pb") })
        val podcasts = PodcastRepository(db, OkHttpClient())
        val transcripts = TranscriptRepository(db.transcripts(), OkHttpClient())
        val ai = object : OnDeviceAi() { override suspend fun available() = false }
        val ads = AdRepository(db.chapters(), db.transcripts(), db.episodes(), db.ads(), AdModel(ai), settings)
        val analyzer = TranscriptAnalyzer(podcasts, db.transcripts(), ads, ChapterModel(ai), settings)
        val downloads = DownloadRepository(context, db.episodes(), db.shows(), EpisodeAudio(context, OkHttpClient()), settings, MainScope())
        val vm = PlayerViewModel(PlayerConnection(context, MainScope()), podcasts, transcripts, analyzer, settings, ads, downloads, ListeningStats(db), EpisodeLevels())
        val transcriptVm = TranscriptViewModel(
            transcripts, podcasts, Transcriptions(context), SpeechModels(context, OkHttpClient()), settings, ads, analyzer,
        )
        rule.setContent {
            CompositionLocalProvider(
                LocalSnackbarHostState provides remember { SnackbarHostState() },
                LocalLayoutDirection provides direction,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
                LocalHapticFeedback provides (feedback ?: LocalHapticFeedback.current),
            ) {
                ProvideUiHaptics({ events.add(it) }) { PodcastsTheme(mode) {
                    PaneWindow(hinge.value) {
                        NowPlayingScreen(controls, vm, transcriptVm, onClose = { closed = true },
                            onOpenEpisode = {}, onOpenShow = {}, onScrubbing = { held = it })
                    }
                } }
            }
        }
        // Its details come from the database a moment later.
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("More options") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Actual production player composable with in-memory source DB and unprepared test player. */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun renderActualPlayerLight() = renderPlayer(ThemeMode.Light)

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun renderActualPlayerDark() = renderPlayer(ThemeMode.Dark)

    private fun renderPlayer(mode: ThemeMode) {
        val artwork = renderCover(files.newFile("synthetic-cover.png"))
        val item = player.currentMediaItem!!
        val id = item.mediaId.toLong()
        player.setMediaItem(item.buildUpon().setMediaMetadata(
            item.mediaMetadata.buildUpon().setArtworkUri(Uri.parse(artwork)).build(),
        ).build())
        runBlocking {
            db.chapters().replace(id, listOf(
                ChapterEntity(id, 0, "Cold open", null, null),
                ChapterEntity(id, 900_000, "Leaving the inland road", null, null),
                ChapterEntity(id, 1_400_000, "Across the harbor", null, null),
                ChapterEntity(id, 2_100_000, "Afterword", null, null),
            ))
        }
        // No prepare/play: show a real seeded local position using the unprepared test player.
        player.seekTo(1_120_000L)
        show(mode)
        rule.onNodeWithText("The long way to the harbor").assertIsDisplayed()
        rule.onNodeWithContentDescription("Play").assertIsDisplayed()
        rule.waitUntil(10_000) {
            val present = rule.onRoot().captureToImage().asAndroidBitmap().let { it.containsRenderCover(.16f, .13f, .84f, .53f) || it.containsRenderCover(.06f, .08f, .28f, .19f) }
            if (!present) Thread.sleep(80)
            present
        }
        capture("player-${mode.name.lowercase()}")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h620dp-mdpi")
    fun largeTextCanReachTheLastPlayerControl() {
        player.seekTo(1_120_000L)
        show(ThemeMode.Dark, fontScale = 1.5f)
        rule.onNodeWithContentDescription("Close player").assertIsDisplayed()
        capture("narrow-initial")
        rule.onNodeWithContentDescription("Output, This phone").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Play").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("narrow-controls")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w900dp-h700dp-land-mdpi")
    fun foldingKeepsTheEpisodeAndPositionOnOnePanel() {
        player.seekTo(1_120_000L)
        show(ThemeMode.Light)
        for (bounds in listOf(IntRect(440, 0, 460, 700), null)) {
            rule.runOnIdle { hinge.value = bounds }
            rule.waitForIdle()
            rule.onNode(hasText("18:40") or hasContentDescription("21:20 left of 40:00")).assertIsDisplayed()
            rule.onNodeWithText("The long way to the harbor").assertIsDisplayed()
            val play = rule.onNodeWithContentDescription("Play").assertIsDisplayed().fetchSemanticsNode()
            assertTrue(if (bounds == null) play.boundsInRoot.left >= 460 else play.boundsInRoot.right <= 440)
            capture(if (bounds == null) "unfolded" else "folded")
        }
    }

    private fun capture(name: String) {
        val output = File("build/podcast-renders/${BuildConfig.FLAVOR}", "$name.png")
        output.parentFile!!.mkdirs()
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
        output.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun `everything can be reached on a small phone`() = checkControls()

    @Test @Config(qualifiers = "w914dp-h411dp-land-420dpi")
    fun `everything fits in landscape`() = checkControls()

    @Test fun `everything fits on a Pixel`() = checkControls()

    @Test fun elapsedTimeStaysLeftInRtl() {
        player.seekTo(1_120_000L)
        show(direction = LayoutDirection.Rtl)
        // A skin that gives the page to one number has no pair to put in order.
        if (rule.onAllNodesWithText("18:40").fetchSemanticsNodes().isEmpty()) return rule.onNodeWithContentDescription("21:20 left of 40:00").assertIsDisplayed().let {}
        val elapsed = rule.onNodeWithText("18:40").fetchSemanticsNode().boundsInRoot
        val remaining = rule.onNodeWithText("\u221221:20").fetchSemanticsNode().boundsInRoot
        assertTrue(elapsed.right < remaining.left)
    }

    /** What was asked for, whether by name or as a plain vibration. A skin may play one name as several beats. */
    private val events = mutableListOf<Any>()
    private val feedbackRecorder = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            events.add(hapticFeedbackType)
        }
    }

    @Test fun miniPlayRequestsOneHaptic() {
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides feedbackRecorder) {
                ProvideUiHaptics({ events.add(it) }) { PodcastsTheme { MiniPlayer(player, expanded = false, onOpen = {}) } }
            }
        }
        rule.onNodeWithContentDescription("Play").performClick()
        rule.runOnIdle { assertEquals(1, events.size) }
    }

    private fun showMini(controls: Player) = rule.setContent { PodcastsTheme { MiniPlayer(controls, expanded = false, onOpen = {}) } }
    private fun saysInMini(text: String) = rule.onNode(hasText(text, substring = true) or hasContentDescription(text, substring = true)).assertExists()

    @Test fun theSmallPlayerKnowsThePlaceBeforeTheEpisodeLoads() {
        player.seekTo(1_680_000)
        showMini(player)
        saysInMini("12 min left")
    }

    @Test fun theSmallPlayerSaysWhyAnEpisodeStopped() {
        var asked by mutableStateOf(false)
        val failed = object : ForwardingPlayer(player) {
            override fun getPlayerError() = PlaybackException("Offline", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
            override fun getPlayWhenReady() = asked
        }
        showMini(failed)
        saysInMini("40 min left")
        asked = true
        player.repeatMode = Player.REPEAT_MODE_ONE
        saysInMini("Check your connection")
    }

    @Test fun eachTransportTapRequestsOneHaptic() {
        // An unprepared ExoPlayer has no seekable timeline. Supply the session commands
        // without preparing external media, so the test actually exercises enabled buttons.
        val seekable = object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands().buildUpon()
                .add(Player.COMMAND_SEEK_FORWARD).add(Player.COMMAND_SEEK_BACK).build()
            override fun isCommandAvailable(command: Int) = availableCommands.contains(command)
            override fun seekForward() = Unit
            override fun seekBack() = Unit
        }
        show(feedback = feedbackRecorder, controls = seekable)
        for (action in listOf("Skip forward 30 seconds", "Skip back 10 seconds", "Play")) {
            rule.runOnIdle { events.clear() }
            rule.onNodeWithContentDescription(action).assertIsEnabled().performClick()
            rule.runOnIdle { assertEquals(action, 1, events.size) }
        }
    }

    /** Only a small or wide window scrolls. */
    private fun SemanticsNodeInteraction.performScrollIfNeeded() = also { runCatching { performScrollTo() } }

    private fun checkControls() {
        show()
        rule.onNodeWithText("The long way to the harbor").assertIsDisplayed()
        for (control in listOf("Skip back 10 seconds", "Play", "Skip forward 30 seconds", "Playback speed, 1.0 times", "Sleep timer", "Transcript", "Output, This phone")) {
            rule.onNodeWithContentDescription(control).performScrollIfNeeded().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        rule.onNodeWithContentDescription("Close player").performScrollIfNeeded().performClick()
        assertTrue(closed)
    }

    private fun threeChapters() = runBlocking {
        val id = player.currentMediaItem!!.mediaId.toLong()
        db.chapters().replace(id, listOf(
            ChapterEntity(id, 0, "Leaving the inland road", null, null),
            ChapterEntity(id, 600_000, "Low tide", null, null),
            ChapterEntity(id, 1_200_000, "The harbor", null, null),
        ))
    }

    /** A skin may draw the name itself or hand it to the seek bar, but it can always be found and pressed. */
    private fun chapter(name: String) = rule.onNode((hasText(name) or hasContentDescription(name)) and hasClickAction())

    @Test fun `the chapter's name opens the list of them`() {
        threeChapters()
        show()
        chapter("Leaving the inland road").assertIsDisplayed().performClick()
        rule.onNodeWithText("Chapters").assertIsDisplayed()
    }

    @Test fun `an ad break offers Skip ad and Not an ad`() {
        runBlocking {
            val id = player.currentMediaItem!!.mediaId.toLong()
            db.chapters().replace(
                id,
                listOf(
                    ChapterEntity(id, 0, "Leaving the inland road", null, null),
                    ChapterEntity(id, 600_000, "Sponsor: Acme", null, null),
                    ChapterEntity(id, 660_000, "The harbor", null, null),
                ),
            )
        }
        show()
        rule.runOnIdle { player.seekTo(610_000) }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Skip ad").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Skip ad").assertIsDisplayed()
        rule.onNodeWithText("Not an ad").assertIsDisplayed().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Skip ad").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun `chapters can be stepped through`() {
        threeChapters()
        show()
        fun actions() = chapter(if (player.currentPosition < 600_000) "Leaving the inland road" else if (player.currentPosition < 1_200_000) "Low tide" else "The harbor")
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].associateBy { it.label }
        rule.runOnUiThread { actions().getValue("Next chapter").action() }
        rule.runOnIdle { assertEquals(600_000L, player.currentPosition) }
        rule.runOnUiThread { player.seekTo(1_200_000) }
        rule.waitUntil(5_000) { rule.onAllNodes((hasText("The harbor") or hasContentDescription("The harbor")) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        // The last chapter: there's nothing after it.
        assertFalse("Next chapter" in actions())
        rule.runOnUiThread { actions().getValue("Previous chapter").action() }
        rule.runOnIdle { assertEquals(600_000L, player.currentPosition) }
    }

    @Test fun `tapping a chapter in the list plays from it`() {
        threeChapters()
        show()
        chapter("Leaving the inland road").performClick()
        rule.onNodeWithText("The harbor").assertIsDisplayed()
        // Once it plays, the moving bars never let the screen go idle.
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("The harbor").performClick()
        rule.runOnUiThread {
            assertEquals(1_200_000L, player.currentPosition)
            assertTrue(player.playWhenReady)
        }
    }

    @Test fun `the sleep timer offers its lengths`() {
        threeChapters()
        show()
        rule.onNodeWithContentDescription("Sleep timer").performClick()
        for (option in listOf("5 minutes", "15 minutes", "30 minutes", "45 minutes", "End of chapter")) rule.onNodeWithContentDescription(option).assertIsDisplayed()
        rule.onNodeWithText("End of episode").assertIsDisplayed()
    }

    @Test fun `Up next lists what follows`() {
        player.addMediaItem(
            MediaItem.Builder().setMediaId("99").setUri("https://example.com/b.mp3")
                .setMediaMetadata(MediaMetadata.Builder().setTitle("What the rain left").setArtist("Field Notes").setDurationMs(2_820_000).build()).build(),
        )
        show()
        rule.onNodeWithContentDescription("Up next").performClick()
        rule.onNodeWithText("What the rain left").assertIsDisplayed()
        rule.onNodeWithText("Field Notes · 47 min").assertIsDisplayed()
        rule.onNodeWithText("Clear queue").performClick()
        rule.onNodeWithText("Nothing up next").assertIsDisplayed()
    }

    @Test fun `the skip buttons follow the player's lengths`() {
        player.setSeekBackIncrementMs(15_000)
        player.setSeekForwardIncrementMs(45_000)
        show()
        rule.onNodeWithContentDescription("Skip back 15 seconds").assertIsDisplayed()
        rule.onNodeWithContentDescription("Skip forward 45 seconds").assertIsDisplayed()
        // Changed in Settings while the player is up.
        rule.runOnIdle { player.setSeekBackIncrementMs(5_000) }
        rule.onNodeWithContentDescription("Skip back 5 seconds").assertIsDisplayed()
    }

    private fun setVideoEpisode(watching: Boolean) {
        val showId = runBlocking { db.shows().followedNow().first().id }
        val vidId = runBlocking {
            db.episodes().insert(
                listOf(
                    EpisodeEntity(
                        showId = showId, guid = "pt-vid", title = "Primary Technology", description = null,
                        publishedAt = 2, durationMs = 3_600_000,
                        audioUrl = "https://example.com/pt.mp3", audioType = "audio/mpeg", audioBytes = null,
                        imageUrl = null, link = null, season = null, number = null, type = null, chaptersUrl = null,
                        videoUrl = "https://example.com/pt.m3u8", videoType = "application/x-mpegURL", isNew = true,
                    ),
                ),
            ).single().also { db.chapters().replace(it, listOf(ChapterEntity(it, 0, "Leaving the inland road", null, null))) }
        }
        player.setMediaItem(
            MediaItem.Builder().setMediaId("$vidId").setUri("https://example.com/pt.mp3").setMediaMetadata(
                MediaMetadata.Builder().setTitle("Primary Technology").setArtist("Field Notes").setDurationMs(3_600_000)
                    .setExtras(Bundle().apply { putBoolean(Args.HAS_VIDEO, true); putBoolean(Args.IS_VIDEO, watching) }).build(),
            ).build(),
        )
    }

    @Test fun `video episodes show the Audio and Video toggle`() {
        setVideoEpisode(watching = false)
        show()
        rule.onNodeWithText("Audio").assertIsDisplayed()
        rule.onNodeWithText("Video").assertIsDisplayed()
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the Audio and Video toggle sits in the middle of the page`() {
        setVideoEpisode(watching = false)
        show()
        val page = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val audio = rule.onNode(hasText("Audio") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val video = rule.onNode(hasText("Video") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertEquals(page.center.x, (audio.left + video.right) / 2, 2f)
        capture("player-video-choice")
    }

    @Test fun `the page is held still only while video is fullscreen`() {
        setVideoEpisode(watching = true)
        show()
        assertFalse(held)
        rule.onNodeWithContentDescription("Fullscreen").performClick()
        rule.runOnIdle { assertTrue(held) }
        rule.onNodeWithContentDescription("Exit fullscreen").performClick()
        rule.runOnIdle { assertFalse(held) }
    }
}
