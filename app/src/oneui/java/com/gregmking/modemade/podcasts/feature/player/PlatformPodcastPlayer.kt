package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppIconGroup
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.PlaybackTimeRow
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.oneui.oneUiGlow
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.motion.Motion

/** The turning arrow, with how many seconds it turns written inside. */
@Composable
internal fun PlatformSkipSign(seconds: Int, forward: Boolean) = Box(Modifier.size(32.dp), Alignment.Center) {
    AppSymbol(if (forward) UiSymbol.SkipForward else UiSymbol.SkipBack, null, Modifier.fillMaxSize())
    // Part of the sign, so it grows with the sign and not with the text.
    val size = with(LocalDensity.current) { 10.dp.toSp() }
    AppStyledText(seconds.toString(), Modemade.tokens.typography.numeric.copy(fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold),
        Modifier.offset(y = 1.dp).clearAndSetSemantics {}, maxLines = 1)
}

/** The page is lit by the cover. As a card, it also stands out from the app beside it at the top, where no light reaches. */
@Composable
internal fun PlatformPodcastBackdrop(parts: PodcastPlayerParts, content: @Composable () -> Unit) {
    val surface = Modemade.tokens.colors.surface
    Box(Modifier.fillMaxSize().oneUiGlow().then(
        if (parts.beside) Modifier.background(Brush.verticalGradient(0f to surface.copy(alpha = 0.4f), 0.7f to surface.copy(alpha = 0f))) else Modifier)) { content() }
}

/**
 * The controls stay where they are. Above them is the cover, what plays next or the chapters. Reading has a page to
 * itself, with its controls on a card. The sleep timer is a list over all of it.
 */
@Composable
internal fun PlatformPodcastPlayer(parts: PodcastPlayerParts) {
    if (parts.view == PlayerView.Transcript) return Reading(parts)
    val stage = if (parts.view == PlayerView.Sleep) PlayerView.Cover else parts.view
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.SpaceBetween) {
            parts.Close()
            parts.TopActions(instead = listOfNotNull(parts.videoAction(), parts.outputAction()))
        }
        AnimatedContent(stage, Modifier.weight(1f).fillMaxWidth(), transitionSpec = { fadeIn(tween(200, 60)) togetherWith fadeOut(tween(100)) }, label = "stage") {
            when (it) {
                PlayerView.UpNext -> parts.Queue(Modifier.fillMaxSize())
                PlayerView.Chapters -> parts.ChapterList(Modifier.fillMaxSize())
                else -> Cover(parts)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 20.dp)) {
            parts.Problem()
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), Arrangement.SpaceBetween) {
                listOf(parts.queueAction(), parts.transcriptAction(), parts.chaptersAction(), parts.sleepAction()).forEach { action ->
                    AppIconButton(action.symbol, action.label, action.onClick, Modifier.semantics { action.value?.let { stateDescription = it } }, enabled = action.enabled, selected = action.checked == true)
                }
            }
            parts.Seek(Modifier.fillMaxWidth().padding(top = 20.dp))
            Times(parts)
            parts.Transport(Modifier.fillMaxWidth(), whole = true)
        }
    }
    if (parts.view == PlayerView.Sleep) PlatformSleepPanel(parts, parts::closeView)
}

/** Up against the line, whose touch area reaches further than it shows. */
@Composable
private fun Times(parts: PodcastPlayerParts) = Box(Modifier.padding(horizontal = 8.dp).offset(y = (-14).dp)) {
    PlaybackTimeRow(
        elapsed = { AppText(parts.elapsed, role = TextRole.Numeric, tone = TextTone.Secondary) },
        remaining = { parts.remaining?.let { AppText("−$it", role = TextRole.Numeric, tone = TextTone.Secondary) } })
}

@Composable
private fun Cover(parts: PodcastPlayerParts) = BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp), Alignment.Center) {
    val type = Modemade.tokens.typography
    // The words keep their room, and the cover takes what's left.
    val side = minOf(maxWidth, maxHeight - 170.dp * LocalDensity.current.fontScale.coerceAtLeast(1f), 236.dp).coerceAtLeast(64.dp)
    Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        if (parts.watching) parts.Video(Modifier.fillMaxWidth().height(side)) else parts.Picture(side, RoundedCornerShape(26.dp), Motion.color())
        AppStyledText(parts.title, type.display, Modifier.padding(top = 28.dp).semantics { heading() }, align = TextAlign.Center, maxLines = 2)
        AppStyledText(parts.show, type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium), Modifier.padding(top = 2.dp).clip(CircleShape).then(parts.showLink()).padding(horizontal = 10.dp, vertical = 4.dp),
            Modemade.tokens.colors.secondaryText, align = TextAlign.Center, maxLines = 1)
        if (parts.hasChapters) AppStyledText(parts.chapterTitle, type.label.copy(fontSize = 15.sp), Modifier.clip(CircleShape).then(parts.chapterLink()).padding(horizontal = 10.dp, vertical = 8.dp),
            align = TextAlign.Center, maxLines = 1)
    }
}

/** The words have the page. What plays is on a card under them. */
@Composable
private fun Reading(parts: PodcastPlayerParts) = Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), Alignment.Center) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            parts.Close()
            parts.searchAction()?.let { AppIconGroup(listOf(it)) }
        }
        AppStyledText(stringResource(R.string.transcript), Modemade.tokens.typography.title, Modifier.semantics { heading() }, maxLines = 1)
    }
    parts.Transcript(Modifier.weight(1f).fillMaxWidth())
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Modemade.tokens.colors.surface.copy(alpha = 0.7f))
        .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)) {
        parts.Problem()
        parts.Seek(Modifier.fillMaxWidth())
        Times(parts)
        parts.Transport(Modifier.fillMaxWidth(), whole = true)
    }
}
