package com.gregmking.modemade.podcasts.navigation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.google.common.util.concurrent.ListenableFuture
import com.gregmking.modemade.podcasts.MainActivity
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.playback.Args
import com.gregmking.modemade.podcasts.playback.Commands
import com.gregmking.modemade.podcasts.playback.PlaybackService
import com.gregmking.modemade.podcasts.playback.PlayerConnection
import com.gregmking.modemade.podcasts.savePicture
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole app in a wide window, with an episode you left off in. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = HiltTestApplication::class, qualifiers = WIDE)
class SidePlayerTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val rule = createEmptyComposeRule()
    @Inject lateinit var db: EarnestDatabase
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var connection: PlayerConnection

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var service: ServiceController<PlaybackService>
    private lateinit var controller: MediaController
    private var leftOff = 0L
    private lateinit var app: ActivityScenario<MainActivity>

    @Before fun setUp() {
        hilt.inject()
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        leftOff = runBlocking {
            settings.setWelcomed()
            val now = System.currentTimeMillis()
            val show = db.shows().insert(ShowEntity(feedUrl = "http://127.0.0.1:1/ferry", title = "Night Ferry", author = null, description = null, imageUrl = null, link = null,
                categories = "", followed = true, followedAt = 1, etag = null, lastModified = null, refreshedAt = now))
            fun episode(title: String, hours: Int, position: Long = 0) = EpisodeEntity(showId = show, guid = title, title = title, description = null, publishedAt = now - hours * 3_600_000L,
                durationMs = 54 * 60_000L, audioUrl = "http://127.0.0.1:1/$hours.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null, season = null, number = null, type = null,
                chaptersUrl = null, isNew = true, positionMs = position, lastPlayedAt = now.takeIf { position > 0 }, videoUrl = "http://127.0.0.1:1/$hours.mp4")
            db.episodes().insert(listOf(episode("The last crossing", 30, 21 * 60_000L), episode("Fog signals", 1))).first()
        }
        service = Robolectric.buildService(PlaybackService::class.java).create()
        val session = service.get().onGetSession(MediaSession.ControllerInfo.createTestOnlyControllerInfo(context.packageName, 0, 0, 0, 0, true, Bundle.EMPTY, true))!!
        controller = MediaController.Builder(context, session.token).buildAsync().await()
        controller.sendCustomCommand(SessionCommand(Commands.PLAY_EPISODE, Bundle.EMPTY), Args.playEpisode(leftOff, null)).await()
        controller.pause()
        connect(controller)
        app = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun tearDown() {
        controller.clearMediaItems()
        controller.release()
        rule.waitForIdle()
        app.close()
        service.destroy()
        db.close()
    }

    private fun <T> ListenableFuture<T>.await(): T {
        repeat(2_000) { if (!isDone) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(5) } }
        return get(1, TimeUnit.SECONDS)
    }

    /** Android binds the app to its service. Here they meet directly. */
    private fun connect(controller: MediaController) {
        fun field(name: String) = PlayerConnection::class.java.getDeclaredField(name).apply { isAccessible = true }
        field("connecting").setBoolean(connection, true)
        @Suppress("UNCHECKED_CAST") (field("_player").get(connection) as MutableStateFlow<MediaController?>).value = controller
    }

    private fun waitFor(description: String) = rule.waitUntil(10_000) { rule.onAllNodes(hasContentDescription(description) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    private fun back() = app.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    private fun gone(description: String) = assertEquals(0, rule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size)

    @Test fun `Back leaves the page first, and then what is open in the player`() {
        waitFor("Sleep timer")
        rule.onNodeWithText("Fog signals").performClick()
        rule.onNodeWithContentDescription("Up next").performClick()
        waitFor("Back")
        back()
        rule.waitForIdle()
        gone("Back")
        rule.onNodeWithContentDescription("Up next").assertIsOn()
        back()
        rule.onNodeWithContentDescription("Up next").assertIsOff()
    }

    @Test @Config(qualifiers = TALL) fun `it rises over the app where there is no room beside it`() {
        waitFor("Play")
        gone("Sleep timer")
    }

    @Test @Config(qualifiers = "w1280dp-h520dp-land-mdpi") fun `everything can be reached in a low window`() {
        waitFor("More options")
        rule.onNodeWithContentDescription("Sleep timer").assertIsDisplayed()
    }

    /** The phone turns, a fold opens or a window is resized, which the app handles without starting over. */
    private fun turn(size: String) {
        RuntimeEnvironment.setQualifiers(size)
        app.onActivity { it.window.decorView.dispatchConfigurationChanged(it.resources.configuration) }
        rule.waitForIdle()
    }

    private fun send(action: String, extras: Intent.() -> Unit = {}) {
        app.onActivity { activity ->
            MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java).apply { isAccessible = true }.let {
                // The scenario knows the app by the intent it started with.
                val first = activity.intent
                it.invoke(activity, Intent(action).apply(extras))
                activity.intent = first
            }
        }
        rule.waitForIdle()
    }

    private fun watch() {
        waitFor("Watch video")
        rule.onNodeWithContentDescription("Watch video").performClick()
        controller.sendCustomCommand(SessionCommand(Commands.SET_VIDEO_MODE, Bundle.EMPTY), Args.videoMode(true)).await()
        waitFor("Fullscreen")
    }

    private fun fillScreen() {
        watch()
        rule.onNodeWithContentDescription("Fullscreen").performClick()
        waitFor("Exit fullscreen")
    }

    @Test fun `what is open in the player goes along when the tablet turns`() {
        waitFor("Sleep timer")
        rule.onNodeWithContentDescription("Up next").performClick()
        turn(TALL)
        waitFor("Close player")
        turn(WIDE)
        gone("Close player")
        rule.onNodeWithContentDescription("Up next").assertIsOn()
    }

    @Test fun `a video that fills the screen still does when the tablet turns`() {
        fillScreen()
        turn(TALL)
        waitFor("Exit fullscreen")
        turn(WIDE)
        waitFor("Exit fullscreen")
    }

    @Test fun `a video in the card stays in sight when the tablet turns`() {
        watch()
        turn(TALL)
        waitFor("Fullscreen")
        waitFor("Close player")
    }

    @Test fun `the player stays away when the tablet turns and you weren't using it`() {
        waitFor("Sleep timer")
        send(MainActivity.ACTION_OPEN_NOW_PLAYING)
        turn(TALL)
        gone("Close player")
    }

    @Test @Config(qualifiers = TALL) fun `closed over the app, it opens again on the cover`() {
        waitFor("Play")
        send(MainActivity.ACTION_OPEN_NOW_PLAYING)
        waitFor("Transcript")
        rule.onNodeWithContentDescription("Transcript").performClick()
        waitFor("Close transcript")
        send(MainActivity.ACTION_OPEN_EPISODE) { putExtra(MainActivity.EXTRA_EPISODE_ID, leftOff) }
        rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("Close transcript").fetchSemanticsNodes().isEmpty() }
        send(MainActivity.ACTION_OPEN_NOW_PLAYING)
        waitFor("Close player")
    }

    @Test fun `a new episode's notification opens its page over a video that fills the screen`() {
        fillScreen()
        send(MainActivity.ACTION_OPEN_EPISODE) { putExtra(MainActivity.EXTRA_EPISODE_ID, leftOff) }
        waitFor("Back")
        gone("Exit fullscreen")
    }

    @Test fun `a video can float from the card`() {
        watch()
        app.onActivity { activity -> MainActivity::class.java.getDeclaredMethod("setFloating", Boolean::class.java).apply { isAccessible = true }.invoke(activity, true) }
        turn("w220dp-h124dp-land-mdpi")
        gone("Sleep timer")
        app.onActivity { activity -> MainActivity::class.java.getDeclaredMethod("setFloating", Boolean::class.java).apply { isAccessible = true }.invoke(activity, false) }
        turn(WIDE)
        waitFor("Sleep timer")
    }

    @Test fun `a page beside it leaves no room for the library too`() {
        waitFor("Sleep timer")
        rule.onNodeWithText("Shows").performClick()
        rule.onNode(hasText("Night Ferry") and hasText("2 new episodes")).performClick()
        waitFor("Back")
        rule.onNode(hasText("Shows") and isSelected()).assertDoesNotExist()
        rule.onNodeWithContentDescription("Sleep timer").assertIsDisplayed()
    }

    @Test fun `what plays stands beside the app and stays there`() {
        waitFor("Sleep timer")
        gone("Close player")
        rule.onNodeWithText("Shows").performClick()
        rule.onNode(hasText("Shows") and isSelected()).assertIsDisplayed()
        rule.onRoot().savePicture("side-player")
        rule.onNodeWithContentDescription("Sleep timer").assertIsDisplayed()
    }
}

private const val WIDE = "w1280dp-h800dp-land-mdpi"
private const val TALL = "w800dp-h1280dp-port-mdpi"
