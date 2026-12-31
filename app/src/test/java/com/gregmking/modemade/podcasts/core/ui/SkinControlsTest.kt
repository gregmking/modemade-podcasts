package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.podcasts.BuildConfig
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.design.PodcastsTheme
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.podcasts.feature.search.PlatformChoiceChips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The controls a page names once, and each skin draws its own way. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h914dp-xhdpi")
class SkinControlsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun aDialogConfirmsAndCloses() {
        var open by mutableStateOf(true)
        var confirmed = 0
        rule.setContent {
            PodcastsTheme(ThemeMode.Dark) {
                if (open) AlertDialog(
                    onDismissRequest = { open = false },
                    title = { Text("Remove download?") },
                    text = { Text("You can download it again.") },
                    confirmButton = { TextButton({ confirmed++; open = false }) { Text("Remove") } },
                    dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
                )
            }
        }
        rule.onNode(isDialog()).assertExists()
        rule.onNodeWithText("You can download it again.").assertExists()
        rule.onNodeWithText("Remove").assertHeightIsAtLeast(40.dp).performClick()
        rule.waitForIdle()
        assertEquals(1, confirmed)
        assertFalse(open)
    }

    @Test
    fun buttonsKeepTheirStateAndSize() {
        var taps = 0
        rule.setContent {
            PodcastsTheme(ThemeMode.Light) {
                Column {
                    Button({ taps++ }) { Text("Go") }
                    FilledTonalButton({ taps++ }, enabled = false) { Text("Wait") }
                    FilterChip(true, { taps++ }, { Text("Season 2") })
                }
            }
        }
        rule.onNodeWithText("Go").assertHeightIsAtLeast(40.dp).performClick()
        rule.onNodeWithText("Wait").assertIsNotEnabled()
        rule.onNodeWithText("Season 2").assertIsSelected().performClick()
        rule.runOnIdle { assertEquals(2, taps) }
    }

    @Test
    fun aLinkInShowNotesIsUnderlined() {
        rule.setContent { PodcastsTheme(ThemeMode.Light) { Text(AnnotatedString.fromHtml("Thanks to <a href=\"https://example.org\">our sponsor</a>.")) } }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("our sponsor", substring = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val drawn = layouts.single().layoutInput.text
        val underlined = drawn.spanStyles.filter { it.item.textDecoration == TextDecoration.Underline }
        assertEquals(listOf("our sponsor"), underlined.map { drawn.text.substring(it.start, it.end) }.distinct())
    }

    @Test
    fun selectedTextTakesTheSkinsAccent() {
        var handle = Color.Unspecified
        var accent = Color.Red
        rule.setContent { PodcastsTheme(ThemeMode.Dark) { handle = LocalTextSelectionColors.current.handleColor; accent = Modemade.tokens.colors.accent } }
        rule.runOnIdle { assertEquals(accent, handle) }
    }

    @Test
    fun oneOfSeveralIsAnnouncedAsAChoice() {
        assumeTrue(BuildConfig.FLAVOR == "nothing")
        rule.setContent { PodcastsTheme(ThemeMode.Light) { PlatformChoiceChips("All", listOf("Science"), 0, {}) } }
        rule.onNodeWithText("Science").assertIsSelected()
            .assert(SemanticsMatcher("radio button") { it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton })
    }

    @Test
    fun everyMappedIconNameHasItsNothingDrawing() {
        // What was drawn with Pixel's icons in this skin before.
        for (icon in listOf(AppIcons.Remove, AppIcons.Share, AppIcons.Delete, AppIcons.OpenInNew, AppIcons.RemoveFromQueue,
            AppIcons.DragHandle, AppIcons.Sync, AppIcons.Fullscreen, AppIcons.FullscreenExit, AppIcons.VolumeOff))
            assertFalse("$icon", nothingGlyph(icon) == null)
    }
}
