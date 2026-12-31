package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.gregmking.modemade.design.nothing.NothingDotReadout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.design.api.AppPlayerActions
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R

/** The turning arrow, with how many seconds it turns written inside. */
@Composable
internal fun PlatformSkipSign(seconds: Int, forward: Boolean) = Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
    AppSymbol(if (forward) UiSymbol.SkipForward else UiSymbol.SkipBack, null, Modifier.fillMaxSize())
    // Part of the sign, so it grows with the sign and not with the text.
    val size = with(LocalDensity.current) { 12.dp.toSp() }
    AppStyledText(seconds.toString(), Modemade.tokens.typography.numeric.copy(fontSize = size, lineHeight = size, fontWeight = FontWeight.SemiBold),
        Modifier.offset(y = 1.dp).clearAndSetSemantics {}, maxLines = 1)
}

/** The page is paper; the cover keeps its colors to itself. */
@Composable
internal fun PlatformPodcastBackdrop(parts: PodcastPlayerParts, content: @Composable () -> Unit) = content()

/**
 * The cover, what's playing, the time left in dots, and the episode as a strip of them. The transcript
 * and the sleep timer take the cover's room, and everything under it stays where the thumb left it.
 */
@Composable
internal fun PlatformPodcastPlayer(parts: PodcastPlayerParts) {
    val type = Modemade.tokens.typography
    val page = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 8.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            parts.Close()
            parts.TopActions(withTranscript = true)
        }
        when (parts.view) {
            PlayerView.Cover -> {
                if (parts.hasVideoChoice) parts.VideoChoice(Modifier.align(Alignment.CenterHorizontally).padding(start = 20.dp, top = 8.dp, end = 20.dp))
                // The cover takes what the rest leaves, so a shorter phone gets a smaller one.
                BoxWithConstraints(page.weight(1f).padding(vertical = 12.dp), Alignment.Center) {
                    if (parts.watching) parts.Video(Modifier.fillMaxSize())
                    else parts.Picture(minOf(maxWidth, maxHeight, 320.dp), RoundedCornerShape(16.dp), Motion.color())
                }
                AppStyledText(parts.title, type.headline, page.semantics { heading() }, maxLines = 3)
                AppStyledText(parts.show, type.body, page.then(parts.showLink()), Modemade.tokens.colors.secondaryText, maxLines = 1)
                parts.Problem(page)
                if (!parts.watching) Readout(parts, page.padding(top = 20.dp))
                Chapter(parts, page)
            }
            PlayerView.Transcript -> {
                AppStyledText(if (parts.hasChapters) parts.chapterTitle else parts.title, type.headline,
                    page.padding(top = 12.dp).then(if (parts.hasChapters) parts.chapterLink() else Modifier).semantics { heading() }, maxLines = 1)
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
                    parts.Transcript(Modifier.fillMaxSize())
                    parts.AdButtons(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 12.dp))
                }
            }
            PlayerView.Sleep -> SleepPage(parts, page.weight(1f).padding(top = 12.dp))
        }
        parts.Seek(page)
        parts.Transport(page.padding(vertical = 12.dp).height(80.dp))
        AppPlayerActions(listOf(parts.speedAction(), parts.sleepAction(), parts.outputAction().copy(value = parts.outputName())), Modifier.padding(horizontal = 12.dp))
    }
}

/** What's left, and of how much. */
@Composable
private fun Readout(parts: PodcastPlayerParts, modifier: Modifier) {
    val left = parts.remaining ?: parts.elapsed
    val length = parts.length
    val spoken = if (length == null) left else stringResource(R.string.time_left_of, left, length)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(12.dp), Alignment.Bottom) {
            NothingDotReadout(left, Modifier.weight(1f))
            if (parts.remaining != null && length != null) AppStyledText(stringResource(R.string.left_of, length), Modemade.tokens.typography.supporting,
                color = Modemade.tokens.colors.secondaryText, maxLines = 1)
        }
    }
}

/** Which chapter, and its name; or the way past an ad while one plays. An episode with neither has no line for them. */
@Composable
private fun Chapter(parts: PodcastPlayerParts, modifier: Modifier) {
    if (!parts.hasChapters && !parts.hasAds) return Spacer(Modifier.height(8.dp))
    val type = Modemade.tokens.typography
    Box(modifier.padding(top = 8.dp).heightIn(min = 56.dp), Alignment.CenterStart) {
        if (parts.ad != null) parts.AdButtons()
        else if (parts.hasChapters) Row(Modifier.fillMaxWidth().then(parts.chapterLink()).heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            AppStyledText(parts.chapterTitle, type.body, Modifier.weight(1f), maxLines = 1)
            AppStyledText(stringResource(R.string.position_of_duration, "${parts.chapterIndex + 1}", "${parts.chapters.size}"), type.supporting,
                color = Modemade.tokens.colors.secondaryText, maxLines = 1)
        }
    }
}
