package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.PlaybackTimeRow
import com.gregmking.modemade.design.api.PlayerAction
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.SkipIcon
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos

@Composable
internal fun PlatformSkipSign(seconds: Int, forward: Boolean) = SkipIcon(seconds, forward, contentDescription = null, size = 42.dp)

/** The picture of what's playing, out of focus, fills the top of the page and drifts while there's sound. */
@Composable
internal fun PlatformPodcastBackdrop(parts: PodcastPlayerParts, content: @Composable () -> Unit) {
    val page = Modemade.tokens.colors.page
    val drift = rememberDrift(parts.moving)
    Box(Modifier.fillMaxSize().clipToBounds().background(page)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val field = maxOf(maxWidth, 390.dp) * 1.56f
            // The size comes first, so the blur can spread past the picture instead of ending at a line.
            AnimatedContent(parts.pictureUrl, Modifier.align(Alignment.TopCenter),
                transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(600)) using null }, label = "picture-field") { url ->
                if (url != null) Artwork(url, field, Modifier.requiredSize(field).graphicsLayer {
                    translationX = (-22 + 46 * drift.floatValue).dp.toPx()
                    translationY = (-60 + 26 * drift.floatValue).dp.toPx()
                    rotationZ = -6f + 14f * drift.floatValue
                    alpha = 0.5f
                }.blur(64.dp, BlurredEdgeTreatment.Unbounded), RoundedCornerShape(0.dp), parts.showArtUrl)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to page.copy(alpha = 0.45f), 0.62f to page.copy(alpha = 0.95f))))
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/** Back and forth in 36 seconds. It stops where it is, and does nothing with animations off. */
@Composable
private fun rememberDrift(moving: Boolean) = remember { mutableFloatStateOf(0f) }.also { drift ->
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        if (!moving || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        var last = -1L
        while (true) withInfiniteAnimationFrameNanos { now ->
            if (last >= 0L) time.floatValue = (time.floatValue + (now - last) / 18e9f) % 2f
            last = now
            drift.floatValue = 0.5f - 0.5f * cos(time.floatValue * PI.toFloat())
        }
    }
}

@Composable
internal fun PlatformPodcastPlayer(parts: PodcastPlayerParts) {
    val type = Modemade.tokens.typography
    val colors = Modemade.tokens.colors
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).navigationBarsPadding()
        .padding(top = 8.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            parts.Close(tinted = true)
            parts.TopActions(tinted = true)
        }
        AnimatedContent(parts.view == PlayerView.Transcript, Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(160, 60)) togetherWith fadeOut(tween(90)) }, label = "view") { transcript ->
            if (transcript) Column(Modifier.fillMaxSize().padding(top = 18.dp)) {
                AppStyledText(parts.title, type.title.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight(700)),
                    Modifier.padding(horizontal = 24.dp).semantics { heading() }, maxLines = 1)
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 18.dp)) {
                    parts.Transcript(Modifier.fillMaxSize())
                    parts.AdButtons(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
                }
            } else Column(Modifier.fillMaxSize()) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    val choice = if (parts.hasVideoChoice) 60.dp else 0.dp
                    val side = minOf(maxWidth * 0.82f, maxHeight - choice)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        parts.VideoChoice()
                        if (parts.watching) parts.Video(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9))
                        else Box(contentAlignment = Alignment.BottomCenter) {
                            parts.Picture(side, RoundedCornerShape(40.dp), tween(500))
                            parts.AdButtons(Modifier.padding(bottom = 16.dp))
                        }
                    }
                    if (parts.watching) parts.AdButtons(Modifier.align(Alignment.BottomCenter))
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppStyledText(parts.title, type.title.copy(fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight(720), letterSpacing = (-0.4).sp, lineBreak = LineBreak.Heading),
                        Modifier.semantics { heading() }, maxLines = 2)
                    AppStyledText(parts.show, type.body.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight(500)),
                        parts.showLink(), colors.secondaryText, maxLines = 1)
                    parts.Problem()
                }
            }
        }
        Column(Modifier.widthIn(max = 480.dp).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(24.dp))
            Box(Modifier.fillMaxWidth()) {
                parts.Seek(Modifier.fillMaxWidth())
                // The bar draws the chapter's name; this makes it something to press.
                if (parts.hasChapters) {
                    val name = parts.chapterTitle
                    Box(parts.chapterLink(Modifier.offset(y = (-24).dp).fillMaxWidth().height(48.dp)).semantics { contentDescription = name })
                }
            }
            val time = type.numeric.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight(550))
            Box(Modifier.offset(y = (-6).dp)) {
                PlaybackTimeRow(
                    elapsed = { AppStyledText(parts.elapsed, time, color = colors.secondaryText) },
                    remaining = { AppStyledText(parts.remaining?.let { "\u2212$it" }.orEmpty(), time, color = colors.secondaryText) })
            }
            Spacer(Modifier.height(8.dp))
            parts.Transport(Modifier.fillMaxWidth().height(88.dp))
            Spacer(Modifier.height(14.dp))
        }
        Toolbar(parts)
    }
    if (parts.view == PlayerView.Sleep) PlatformSleepPanel(parts, parts::closeView)
}

/** Speed, sleep, transcript and output, on a toolbar that floats over the page. */
@Composable
private fun Toolbar(parts: PodcastPlayerParts) {
    val colors = Modemade.tokens.colors
    val minutes = parts.sleep.minutesLeft
    Row(Modifier.shadow(6.dp, CircleShape, ambientColor = colors.accent, spotColor = colors.accent).clip(CircleShape).background(colors.surface).height(56.dp).widthIn(min = 280.dp).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        val speed = parts.speedAction()
        Tool(speed) { Text(speed.value.orEmpty(), style = Strong(16), maxLines = 1) }
        Tool(parts.sleepAction()) {
            Icon(painterResource(AppIcons.Bedtime), null, Modifier.size(22.dp))
            if (parts.sleep.on && minutes != null) Text(minutes.toString(), style = Strong(14), maxLines = 1)
        }
        val transcript = parts.transcriptAction()
        Tool(transcript) { Icon(painterResource(AppIcons.Transcribe), null, Modifier.size(22.dp)) }
        Tool(parts.outputAction()) {
            Icon(painterResource(if (parts.outputCasting) AppIcons.CastConnected else if (parts.outputHeadphones) AppIcons.Headphones else AppIcons.MobileSpeaker), null, Modifier.size(22.dp))
        }
    }
}

@Composable
private fun Strong(size: Int) = MaterialTheme.typography.titleMedium.copy(fontSize = size.sp, fontWeight = FontWeight(700), fontFeatureSettings = "tnum")

@Composable
private fun Tool(action: PlayerAction, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberUiHaptics()
    val on = action.checked == true
    val fill by animateColorAsState(if (on) scheme.primary else Color.Transparent, tween(160), label = "tool-fill")
    val ink by animateColorAsState(if (on) scheme.onPrimary else scheme.onSurface, tween(160), label = "tool-ink")
    val press = { haptic(UiHaptic.Press); action.onClick() }
    Row(Modifier.height(48.dp).clip(CircleShape).then(action.checked?.let { Modifier.toggleable(it, role = Role.Switch) { press() } } ?: Modifier.pressable(press))
        .semantics { contentDescription = action.label }.padding(vertical = 2.dp).background(fill, CircleShape).widthIn(min = 52.dp).fillMaxHeight().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        CompositionLocalProvider(LocalContentColor provides ink, content = content)
    }
}
