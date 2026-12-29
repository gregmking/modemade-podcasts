package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * The time left, as big as it goes, then the chapter and a ruler of minutes. The transcript and the sleep timer
 * take that same room, and everything under it stays where the thumb left it.
 */
@Composable
internal fun PlatformPodcastPlayer(parts: PodcastPlayerParts) {
    val page = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 8.dp)) {
        Row(page, horizontalArrangement = Arrangement.SpaceBetween) {
            parts.Close()
            parts.TopActions(withTranscript = true)
        }
        when (parts.view) {
            PlayerView.Cover -> {
                Gap(22f)
                Header(parts, page)
                if (parts.watching) {
                    Column(page.weight(218f).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        parts.VideoChoice()
                        parts.Video(Modifier.weight(1f).fillMaxWidth())
                    }
                } else {
                    if (parts.hasVideoChoice) parts.VideoChoice(Modifier.padding(start = 24.dp, top = 12.dp))
                    Gap(32f)
                    Readout(parts, page)
                }
                Gap(if (parts.watching) 16f else 50f)
                Chapter(parts, page)
                Gap(38f)
                parts.Seek(Modifier.fillMaxWidth())
            }
            PlayerView.Transcript -> {
                AppStyledText(if (parts.hasChapters) parts.chapterTitle else parts.title,
                    Modemade.tokens.typography.hero.copy(fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
                    page.padding(top = 18.dp).then(if (parts.hasChapters) parts.chapterLink() else Modifier).semantics { heading() }, maxLines = 1)
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 20.dp)) {
                    parts.Transcript(Modifier.fillMaxSize())
                    parts.AdButtons(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 12.dp))
                }
                parts.Seek(Modifier.fillMaxWidth(), compact = true)
            }
            PlayerView.Sleep -> {
                SleepPage(parts, Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp))
                parts.Seek(Modifier.fillMaxWidth(), compact = true)
            }
        }
        parts.Transport(Modifier.fillMaxWidth().height(80.dp))
        Spacer(Modifier.height(10.dp))
        AppPlayerActions(listOf(parts.speedAction(), parts.sleepAction(), parts.outputAction()), page)
    }
}

/** Gaps share what's left in these proportions, so a shorter phone tightens evenly. */
@Composable
private fun ColumnScope.Gap(share: Float) = Spacer(Modifier.weight(share))

@Composable
private fun Header(parts: PodcastPlayerParts, modifier: Modifier) {
    val type = Modemade.tokens.typography
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        parts.Picture(84.dp, Modemade.tokens.shapes.artwork, Motion.color(), url = parts.showArtUrl ?: parts.pictureUrl)
        Column(Modifier.weight(1f)) {
            AppStyledText(parts.title, type.title.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, lineBreak = LineBreak.Heading),
                Modifier.semantics { heading() }, maxLines = 2)
            AppStyledText(parts.show, type.supporting.copy(fontSize = 14.sp, lineHeight = 20.sp), parts.showLink(), Modemade.tokens.colors.secondaryText, maxLines = 1)
            parts.Problem()
        }
    }
}

/** What's left. It gets smaller only when an hour makes it wider than the page. */
@Composable
private fun Readout(parts: PodcastPlayerParts, modifier: Modifier) = Column(modifier) {
    val style = Modemade.tokens.typography.readout.copy(fontSize = 124.sp, lineHeight = 116.sp, letterSpacing = (-12).sp)
    val left = parts.remaining ?: parts.elapsed
    val length = parts.length
    val spoken = if (length == null) left else stringResource(R.string.time_left_of, left, length)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
            val room = with(LocalDensity.current) { (maxWidth + 14.dp).toPx() / (style.fontSize.toPx() * 0.503f) }
            val fit = (room / left.length).coerceIn(0.4f, 1f)
            Box(Modifier.height(116.dp).offset(x = (-6).dp, y = (-15).dp), contentAlignment = Alignment.CenterStart) {
                AppStyledText(left, style.copy(fontSize = style.fontSize * fit, lineHeight = style.lineHeight * fit, letterSpacing = style.letterSpacing * fit), maxLines = 1, spill = true)
            }
        }
        AppStyledText(if (parts.remaining == null || length == null) "" else stringResource(R.string.left_of, length), Modemade.tokens.typography.numeric,
            Modifier.clearAndSetSemantics {}, Modemade.tokens.colors.secondaryText, maxLines = 1)
    }
}

/** Which chapter, and its name; or the way past an ad while one plays. */
@Composable
private fun Chapter(parts: PodcastPlayerParts, modifier: Modifier) {
    val type = Modemade.tokens.typography
    val colors = Modemade.tokens.colors
    val line = modifier.drawBehind { drawLine(colors.line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }.padding(top = 14.dp)
    if (parts.ad != null) Box(line.height(60.dp), contentAlignment = Alignment.CenterStart) { parts.AdButtons() }
    else if (parts.hasChapters) Column(line.then(parts.chapterLink()).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppStyledText(stringResource(R.string.position_of_duration, "${parts.chapterIndex + 1}", "${parts.chapters.size}"), type.numeric, color = colors.secondaryText)
        AppStyledText(parts.chapterTitle, type.hero.copy(fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp), maxLines = 1)
    }
    else Spacer(Modifier.height(74.dp).fillMaxHeight())
}
