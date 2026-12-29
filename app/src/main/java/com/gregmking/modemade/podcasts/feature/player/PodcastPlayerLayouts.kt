package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppPlayerActions
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.PlaybackTimeRow
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.artCorner

/*
 * The player for a wide or short window, or large text: every control in reading order, with room to grow.
 * A phone at ordinary sizes gets the skin's own page instead, PlatformPodcastPlayer.
 */

/** The cover, the video or the transcript on one side, and the controls on the other. */
@Composable
internal fun PodcastWidePlayer(parts: PodcastPlayerParts) = Row(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { Stage(parts, minOf(maxWidth, maxHeight, 480.dp)) }
    Column(Modifier.weight(1f).fillMaxHeight()) {
        Top(parts)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Scrolls only when it has to, so a swipe down still closes the player.
            val scroll = rememberScrollState()
            Column(Modifier.widthIn(max = 560.dp).verticalScroll(scroll, enabled = scroll.maxValue > 0)) { Controls(parts) }
        }
    }
}

@Composable
internal fun PodcastScrollingPlayer(parts: PodcastPlayerParts) = BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val scroll = rememberScrollState()
    val stage = minOf(maxWidth - 80.dp, maxHeight * if (maxHeight < 640.dp) 0.2f else 0.32f, 280.dp)
    // Split screen has no room for a cover, though the transcript is still worth scrolling to.
    val short = maxHeight < 540.dp && parts.view != PlayerView.Transcript && !parts.watching
    Column(Modifier.widthIn(max = 560.dp).fillMaxSize().verticalScroll(scroll, enabled = scroll.maxValue > 0).safeDrawingPadding()
        .padding(horizontal = Modemade.tokens.spacing.page.coerceAtLeast(16.dp), vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Top(parts)
        if (!short) Stage(parts, stage, Modifier.height(if (parts.view == PlayerView.Transcript) 320.dp else stage))
        Controls(parts)
    }
}

@Composable
private fun Top(parts: PodcastPlayerParts) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    parts.Close(tinted = true)
    parts.TopActions(tinted = true)
}

@Composable
private fun Stage(parts: PodcastPlayerParts, size: Dp, modifier: Modifier = Modifier) = when {
    parts.view == PlayerView.Transcript -> parts.Transcript(modifier.fillMaxWidth())
    parts.watching -> parts.Video(modifier.fillMaxWidth().aspectRatio(16f / 9))
    else -> parts.Picture(size, RoundedCornerShape(artCorner(size)), Modemade.tokens.motion.fadeSpec, modifier)
}

@Composable
private fun Controls(parts: PodcastPlayerParts) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp)) {
    parts.VideoChoice()
    Column(Modifier.fillMaxWidth()) {
        AppStyledText(parts.title, Modemade.tokens.typography.headline, Modifier.semantics { heading() }, maxLines = 4)
        AppText(parts.show, parts.showLink(Modifier.heightIn(min = 48.dp)).wrapContentHeight(), TextRole.Title, TextTone.Secondary, maxLines = 2)
        if (parts.hasChapters) AppText(stringResource(R.string.chapter_now, parts.chapterIndex + 1, parts.chapters.size, parts.chapterTitle),
            parts.chapterLink(Modifier.fillMaxWidth().heightIn(min = 48.dp)).wrapContentHeight(), TextRole.Body, maxLines = 2)
    }
    parts.Problem()
    parts.AdButtons()
    Column {
        parts.Seek()
        PlaybackTimeRow(
            elapsed = { AppText(parts.elapsed, role = TextRole.Numeric) },
            remaining = { AppText(parts.remaining?.let { "\u2212$it" }.orEmpty(), role = TextRole.Numeric, tone = TextTone.Secondary) })
    }
    parts.Transport()
    AppPlayerActions(listOf(parts.speedAction(), parts.sleepAction(), parts.transcriptAction(), parts.outputAction()))
}
