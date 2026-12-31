package com.gregmking.modemade.podcasts.feature

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.EpisodeWithShow
import com.gregmking.modemade.podcasts.data.transcript.StoredTranscript
import com.gregmking.modemade.podcasts.data.db.TranscriptEntity
import com.gregmking.modemade.podcasts.data.db.TranscriptLineEntity
import com.gregmking.modemade.podcasts.data.downloads.DownloadStatus
import com.gregmking.modemade.podcasts.data.downloads.DownloadTask
import com.gregmking.modemade.podcasts.data.network.LoginRequired
import com.gregmking.modemade.podcasts.data.network.ProtectionSpace
import com.gregmking.modemade.podcasts.feature.episodes.ChapterRow
import com.gregmking.modemade.podcasts.feature.home.ActiveDownloadItem
import com.gregmking.modemade.podcasts.feature.home.DownloadingRow
import com.gregmking.modemade.podcasts.feature.search.FeedLoginDialog
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptState
import com.gregmking.modemade.podcasts.feature.transcript.TranscriptView
import com.gregmking.modemade.podcasts.feature.welcome.WelcomeScreen
import com.gregmking.modemade.podcasts.savePicture
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pictures of what the tests of whole pages don't reach. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PartsTest {
    @get:Rule val rule = createComposeRule()

    private fun set(mode: ThemeMode, content: @Composable () -> Unit) {
        rule.setContent { PodcastsTheme(mode) { Box(Modifier.fillMaxSize().background(Modemade.tokens.colors.page)) { content() } } }
    }

    private val episode = EpisodeEntity(showId = 1, guid = "a", title = "A long walk from the old pier to the north beach",
        description = null, publishedAt = 0, durationMs = null, audioUrl = "https://example.org/a", audioType = null, audioBytes = null, imageUrl = null,
        link = null, season = null, number = null, type = null, chaptersUrl = null)

    @Composable private fun Rows() = Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) {
        Column {
            listOf(DownloadStatus.WaitingForUnmetered, DownloadStatus.Running, DownloadStatus.Failed).forEachIndexed { i, status ->
                DownloadingRow(ActiveDownloadItem(EpisodeWithShow(episode, "Harbor Radio", null), DownloadTask("$i", status, 0.5f)), i, 3, {}, {})
            }
        }
        Column {
            repeat(2) { ChapterRow(ChapterEntity(1, it * 60_000L, "Chapter ${it + 1}", null, null), it, 2, it == 0, false, Modemade.tokens.colors.surface, {}, progress = { 0.4f }.takeIf { _ -> it == 0 }) }
        }
    }

    @Test fun rowsLight() { set(ThemeMode.Light) { Rows() }; save("rows-light") }
    @Test fun rowsDark() { set(ThemeMode.Dark) { Rows() }; save("rows-dark") }
    @Test fun rowsRightToLeft() {
        set(ThemeMode.Light) { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Rows() } }
        save("rows-rtl")
    }

    private val transcript = TranscriptState.Ready(StoredTranscript(TranscriptEntity(1, "show", true, createdAt = 0),
        listOf("Harbor lights", "Docking at dawn", "The dawn chorus").mapIndexed { i, text -> TranscriptLineEntity(1, i, i * 5000L, null, "June".takeIf { i == 0 }, text) }))

    @Test fun transcriptSearch() {
        set(ThemeMode.Dark) { TranscriptView(transcript, null, {}, {}, {}, {}, searchOpen = true) }
        rule.onNode(hasSetTextAction()).performTextInput("dawn")
        rule.mainClock.advanceTimeBy(1_000)
        save("transcript-search")
    }

    @Test fun transcriptMissing() {
        set(ThemeMode.Light) { TranscriptView(TranscriptState.None(120_000_000), null, {}, {}, {}, {}) }
        save("transcript-none")
    }

    @Test fun welcome() {
        set(ThemeMode.Light) { WelcomeScreen(importing = false, onFindShow = {}, onImport = {}) }
        rule.onNodeWithText("Find a show").assertExists()
        save("welcome")
    }

    @Test fun signIn() {
        set(ThemeMode.Light) { FeedLoginDialog(LoginRequired(ProtectionSpace("https://example.org", "Test", true), true), {}) {} }
        rule.onNode(isDialog()).savePicture("sign-in")
    }

    private fun save(name: String) = rule.onRoot().savePicture(name)
}
