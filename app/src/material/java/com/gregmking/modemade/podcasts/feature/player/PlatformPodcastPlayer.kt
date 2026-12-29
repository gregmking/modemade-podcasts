package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.PlaybackTimeRow
import com.gregmking.modemade.design.material.MaterialPlayer
import com.gregmking.modemade.design.material.MaterialPlayerStage
import com.gregmking.modemade.design.material.MaterialTool
import com.gregmking.modemade.design.material.MaterialToolbar
import com.gregmking.modemade.design.material.PlayerCorner
import com.gregmking.modemade.design.material.playerPage
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.SkipIcon

@Composable
internal fun PlatformSkipSign(seconds: Int, forward: Boolean) = SkipIcon(seconds, forward, contentDescription = null, size = 40.dp)

/** One quiet color from the picture. */
@Composable
internal fun PlatformPodcastBackdrop(@Suppress("UNUSED_PARAMETER") parts: PodcastPlayerParts, content: @Composable () -> Unit) {
    val page by animateColorAsState(playerPage, tween(300), label = "player-page")
    Box(Modifier.fillMaxSize().background(page)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface, content = content)
    }
}

@Composable
internal fun PlatformPodcastPlayer(parts: PodcastPlayerParts) {
    val type = MaterialTheme.typography
    val colors = Modemade.tokens.colors
    MaterialPlayer(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).navigationBarsPadding(),
        top = {
            parts.Close()
            parts.TopActions()
        },
        stage = {
            AnimatedContent(parts.view == PlayerView.Transcript, Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = { fadeIn(tween(160, 60)) togetherWith fadeOut(tween(90)) }, label = "view") { transcript ->
                if (transcript) Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    AppStyledText(parts.title, type.titleLarge, Modifier.padding(horizontal = 24.dp).semantics { heading() }, maxLines = 1)
                    Box(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp)) {
                        parts.Transcript(Modifier.fillMaxSize())
                        parts.AdButtons(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
                    }
                } else Column(Modifier.fillMaxSize()) {
                    MaterialPlayerStage(parts.title, { room ->
                        val side = room - if (parts.hasVideoChoice) 60.dp else 0.dp
                        Box(contentAlignment = Alignment.BottomCenter) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                parts.VideoChoice()
                                if (parts.watching) parts.Video(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9))
                                else parts.Picture(side, RoundedCornerShape(PlayerCorner), tween(500))
                            }
                            parts.AdButtons(Modifier.padding(bottom = 16.dp))
                        }
                    }) {
                        AppStyledText(parts.show, type.bodyLarge, parts.showLink(), colors.secondaryText, maxLines = 1)
                        parts.Problem()
                    }
                }
            }
        },
        controls = {
            Box(Modifier.fillMaxWidth()) {
                parts.Seek(Modifier.fillMaxWidth())
                // The bar draws the chapter's name; this makes it something to press.
                if (parts.hasChapters) {
                    val name = parts.chapterTitle
                    Box(parts.chapterLink(Modifier.offset(y = (-24).dp).fillMaxWidth().height(48.dp)).semantics { contentDescription = name })
                }
            }
            val time = type.bodyMedium.copy(fontFeatureSettings = "tnum")
            PlaybackTimeRow(
                elapsed = { AppStyledText(parts.elapsed, time, color = colors.secondaryText) },
                remaining = { AppStyledText(parts.remaining?.let { "\u2212$it" }.orEmpty(), time, color = colors.secondaryText) })
            Spacer(Modifier.height(16.dp))
            parts.Transport(Modifier.fillMaxWidth().height(88.dp))
        },
        tools = { Tools(parts) })
    if (parts.view == PlayerView.Sleep) PlatformSleepPanel(parts, parts::closeView)
}

/** Speed, sleep, transcript and output. */
@Composable
private fun Tools(parts: PodcastPlayerParts) = MaterialToolbar {
    val label = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
    val minutes = parts.sleep.minutesLeft
    val speed = parts.speedAction()
    MaterialTool(speed) { Text(speed.value.orEmpty(), style = label, maxLines = 1) }
    MaterialTool(parts.sleepAction()) {
        Icon(painterResource(AppIcons.Bedtime), null, Modifier.size(24.dp))
        if (parts.sleep.on && minutes != null) Text(minutes.toString(), style = label, maxLines = 1)
    }
    MaterialTool(parts.transcriptAction()) { Icon(painterResource(AppIcons.Transcribe), null, Modifier.size(24.dp)) }
    MaterialTool(parts.outputAction()) {
        Icon(painterResource(if (parts.outputCasting) AppIcons.CastConnected else if (parts.outputHeadphones) AppIcons.Headphones else AppIcons.MobileSpeaker), null, Modifier.size(24.dp))
    }
}
