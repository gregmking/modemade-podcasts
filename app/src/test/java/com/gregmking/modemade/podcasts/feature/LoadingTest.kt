package com.gregmking.modemade.podcasts.feature

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.DownloadMark
import com.gregmking.modemade.podcasts.core.ui.LoadingIndicator
import com.gregmking.modemade.podcasts.core.ui.RefreshIndicator
import com.gregmking.modemade.podcasts.data.backup.TransferProgress
import com.gregmking.modemade.podcasts.feature.settings.SettingRow
import com.gregmking.modemade.podcasts.feature.settings.importingLabel
import com.gregmking.modemade.podcasts.feature.transcript.TranscribingProgress
import com.gregmking.modemade.podcasts.feature.welcome.WelcomeScreen
import com.gregmking.modemade.podcasts.transcription.TranscriptionStatus
import com.gregmking.modemade.podcasts.transcription.TranscriptionWorker
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The app's own signs of something going on, in both looks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoadingTest {
    @get:Rule val rule = createComposeRule()

    @Test fun anImportCountsItsShowsOnTheWelcome() {
        rule.mainClock.autoAdvance = false
        rule.setContent { PodcastsTheme { WelcomeScreen(importing = true, onFindShow = {}, onImport = {}, progress = TransferProgress(22, 38)) } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Following shows · 22 of 38").assertIsDisplayed().assertIsNotEnabled()
        save("loading-welcome")
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun smallSigns() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            PodcastsTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(24.dp), Arrangement.spacedBy(24.dp)) {
                        LoadingIndicator()
                        DownloadMark(0.6f, "Cancel download")
                        val pull = rememberPullToRefreshState()
                        PullToRefreshBox(true, {}, Modifier.fillMaxWidth().height(120.dp), pull, indicator = { RefreshIndicator(pull, true, Modifier.align(Alignment.TopCenter)) }) {}
                        SettingRow(AppIcons.UploadFile, "Import shows", importingLabel(TransferProgress(22, 38)), 0, 1, null, busy = true, progress = { 22 / 38f })
                        TranscribingProgress(TranscriptionStatus.Running(TranscriptionWorker.Stage.entries.first { it != TranscriptionWorker.Stage.Unpack }, 0.4f), {})
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(500)
        // A screen reader hears how far the download is, too.
        rule.onNode(hasContentDescription("Cancel download") and hasProgressBarRangeInfo(ProgressBarRangeInfo(0.6f, 0f..1f))).assertIsDisplayed()
        rule.onAllNodes(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertCountEquals(2) // loading and refreshing
        rule.onNodeWithText("Following shows · 22 of 38").assertIsDisplayed()
        save("loading-pieces")
    }

    private fun save(name: String) {
        val output = File("build/podcast-renders/${BuildConfig.FLAVOR}", "$name.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
