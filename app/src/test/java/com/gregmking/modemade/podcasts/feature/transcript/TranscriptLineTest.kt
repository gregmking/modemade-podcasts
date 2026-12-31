package com.gregmking.modemade.podcasts.feature.transcript

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h915dp-420dpi")
class TranscriptLineTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `a line is as wide while it's said as before`() {
        val words = "Wandering home, the long way round the mountain"
        var said by mutableStateOf(false)
        rule.setContent {
            PodcastsTheme { PlatformTranscriptLine(AnnotatedString(words), null, searching = false, said = said, quiet = !said, press = Modifier) {} }
        }
        fun width(): Float {
            val layout = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(words).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
            return layout.single().multiParagraph.intrinsics.maxIntrinsicWidth
        }
        val before = width()
        rule.runOnIdle { said = true }
        assertEquals(before, width(), 0f)
    }
}
