package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.Spacer
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppStyledText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.gregmking.modemade.design.api.AppIconGroup
import com.gregmking.modemade.design.api.AppSeekBar
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.AppTransport
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.PlayerAction
import com.gregmking.modemade.design.api.SeekChapter
import com.gregmking.modemade.design.api.SoundLevels
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import java.text.DecimalFormat

/** What the middle of the player shows. */
internal enum class PlayerView { Cover, Transcript, Sleep,
    /** Only where the skin has these in the player, and not in a panel over it. */
    UpNext, Chapters }

/** One of the two buttons that skip by seconds. */
internal data class SkipButton(val seconds: Int, val enabled: Boolean, val onClick: () -> Unit)

/**
 * Everything the podcast player draws, worked out once and the same for every skin. A skin only decides
 * where each piece goes and how big it is.
 */
@Stable
internal class PodcastPlayerParts(
    val player: Player,
    val title: String,
    val show: String,
    private val onShow: (() -> Unit)?,
    val showArtUrl: String?,
    /** The chapter's own picture, or the show's. The page takes its colors from it. */
    val pictureUrl: String?,
    val showPause: Boolean,
    val canPlay: Boolean,
    private val onToggle: () -> Unit,
    /** Sound is coming out now. */
    val moving: Boolean,
    val back: SkipButton,
    val forward: SkipButton,
    val chapters: List<ChapterEntity>,
    private val chapterNow: State<Int>,
    val durationMs: Long,
    private val position: () -> Long,
    private val levels: SoundLevels?,
    private val seekKey: Any?,
    private val canSeek: Boolean,
    private val onSeek: (Float) -> Unit,
    private val previewed: State<Float?>,
    private val onPreview: (Float?) -> Unit,
    private val onScrubbing: (Boolean) -> Unit,
    private val elapsedText: State<String>,
    private val remainingText: State<String?>,
    val failed: Boolean,
    val speed: Float,
    private val onSpeed: () -> Unit,
    val sleep: SleepState,
    val onSleep: (Int) -> Unit,
    private val output: PodcastOutput,
    private val hasVideo: Boolean,
    val watching: Boolean,
    private val onWatch: (Boolean) -> Unit,
    private val onFullscreen: () -> Unit,
    private val fullscreen: Boolean,
    val view: PlayerView,
    private val setView: (PlayerView) -> Unit,
    private val canSearch: Boolean,
    private val searching: Boolean,
    private val onSearch: (Boolean) -> Unit,
    /** Null where the player has a place of its own and stays. */
    private val onClose: (() -> Unit)?,
    private val onQueue: () -> Unit,
    private val onChapters: () -> Unit,
    private val more: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit,
    private val canOpenMore: Boolean,
    private val transcript: @Composable (Modifier) -> Unit,
    private val hasNext: Boolean,
    private val onNext: () -> Unit,
    private val queue: @Composable ColumnScope.() -> Unit,
    private val chapterList: @Composable ColumnScope.() -> Unit,
) {
    /** The player is a card beside the app. */
    val beside get() = onClose == null
    val scrubbing get() = previewed.value != null
    /** The time played, or the time under the finger. */
    val elapsed get() = elapsedText.value
    /** What's left, without a sign. Null when the length isn't known. */
    val remaining get() = remainingText.value
    val length get() = durationMs.takeIf { it > 0 }?.let(::clockTime)
    /** Chapters are worth showing only when there is more than one. */
    val hasChapters get() = chapters.size > 1
    val chapterIndex get() = chapterNow.value
    val chapterTitle get() = chapters.getOrNull(chapterIndex)?.title ?: chapters.firstOrNull()?.title.orEmpty()
    val hasVideoChoice get() = hasVideo && view == PlayerView.Cover

    @Composable
    fun Close(modifier: Modifier = Modifier, tinted: Boolean = false) {
        val action = if (view == PlayerView.Cover || view == PlayerView.UpNext || view == PlayerView.Chapters) onClose?.let { PlayerAction(stringResource(R.string.close_player), UiSymbol.Down, it) }
            else PlayerAction(stringResource(if (view == PlayerView.Transcript) R.string.close_transcript else R.string.close_sleep_timer), UiSymbol.Down, ::closeView)
        // What stands across from it keeps its side.
        if (action == null) Spacer(modifier) else AppIconGroup(listOf(action), modifier, tinted)
    }

    /** Up next and everything else, with the transcript for a skin that keeps it up here. [instead] takes the place of Up next. */
    @Composable
    fun TopActions(modifier: Modifier = Modifier, withTranscript: Boolean = false, tinted: Boolean = false, instead: List<PlayerAction>? = null) {
        var open by remember { mutableStateOf(false) }
        Box(modifier) {
            AppIconGroup(buildList {
                if (view == PlayerView.Transcript && canSearch) add(PlayerAction(stringResource(R.string.transcript_search), UiSymbol.Search,
                    { onSearch(!searching) }, checked = searching))
                if (withTranscript) add(transcriptAction())
                if (instead != null) addAll(instead) else add(PlayerAction(stringResource(R.string.up_next), UiSymbol.UpNext, onQueue))
                add(PlayerAction(stringResource(R.string.more_options), UiSymbol.More, { open = true }, enabled = canOpenMore))
            }, tinted = tinted)
            Box(Modifier.align(Alignment.CenterEnd).size(48.dp)) { more(open) { open = false } }
        }
    }

    @Composable
    fun transcriptAction(): PlayerAction {
        val on = view == PlayerView.Transcript
        return PlayerAction(stringResource(R.string.transcript), UiSymbol.Transcript, { setView(if (on) PlayerView.Cover else PlayerView.Transcript) }, checked = on)
    }

    /** Up next, for a skin that shows it in the player. */
    @Composable
    fun queueAction(): PlayerAction = PlayerAction(stringResource(R.string.up_next), UiSymbol.UpNext, onQueue, checked = view == PlayerView.UpNext)

    @Composable
    fun chaptersAction(): PlayerAction = PlayerAction(stringResource(R.string.chapters), UiSymbol.Chapters, onChapters, enabled = hasChapters, checked = view == PlayerView.Chapters)

    /** Listen or watch, as one button. Null for an episode without a video. */
    @Composable
    fun videoAction(): PlayerAction? = if (!hasVideoChoice) null
        else PlayerAction(stringResource(R.string.watch_video), UiSymbol.Video, { onWatch(!watching) }, checked = watching)

    @Composable
    fun searchAction(): PlayerAction? = if (view != PlayerView.Transcript || !canSearch) null
        else PlayerAction(stringResource(R.string.transcript_search), UiSymbol.Search, { onSearch(!searching) }, checked = searching)

    @Composable
    fun speedAction(): PlayerAction {
        val value = formatSpeed(speed)
        return PlayerAction(stringResource(R.string.speed_button, value), UiSymbol.Equalizer, onSpeed,
            value = stringResource(R.string.speed_value, value), name = stringResource(R.string.speed), showValue = true)
    }

    @Composable
    fun sleepAction(): PlayerAction {
        val minutes = sleep.minutesLeft
        return PlayerAction(stringResource(R.string.sleep_timer), UiSymbol.Timer, { setView(if (view == PlayerView.Sleep) PlayerView.Cover else PlayerView.Sleep) },
            checked = if (sleep.on) true else null,
            value = when {
                !sleep.on -> stringResource(R.string.sleep_off)
                minutes == null -> stringResource(R.string.sleep_on)
                else -> stringResource(R.string.running_time_minutes, minutes)
            }, name = stringResource(R.string.sleep_short))
    }

    @Composable
    fun outputName() = output.name ?: stringResource(output.fallback)

    @Composable
    fun outputAction() = PlayerAction(stringResource(R.string.output_on, outputName()),
        if (output.casting) UiSymbol.Cast else if (output.headphones) UiSymbol.Headphones else UiSymbol.Output, output.open,
        name = stringResource(R.string.output))

    val outputCasting get() = output.casting
    val outputHeadphones get() = output.headphones

    /** The show's name; a tap opens its page. */
    @Composable
    fun showLink(modifier: Modifier = Modifier): Modifier = if (onShow == null) modifier
        else modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.go_to_show), onClick = onShow)

    /** The chapter's picture or the show's cover, or the video itself. It swaps as chapters change. */
    @Composable
    fun Picture(size: Dp, shape: Shape, change: FiniteAnimationSpec<Float>, modifier: Modifier = Modifier, url: String? = pictureUrl) = AnimatedContent(url, modifier,
        transitionSpec = { (fadeIn(change) + scaleIn(change, initialScale = 0.96f)) togetherWith fadeOut(change) }, label = "picture") { shown ->
        Artwork(shown, size, shape = shape, fallbackUrl = showArtUrl, title = show)
    }

    @Composable
    fun Video(modifier: Modifier = Modifier) = InlineVideoFrame(player, onFullscreen, modifier, active = !fullscreen)

    /** Listen or watch, for an episode that has both. */
    @Composable
    fun VideoChoice(modifier: Modifier = Modifier) {
        if (hasVideoChoice) AudioVideoToggle(watching, onWatch, modifier)
    }

    @Composable
    fun Problem(modifier: Modifier = Modifier) {
        if (failed) AppText(stringResource(R.string.playback_failed), modifier.fillMaxWidth(), tone = TextTone.Error, maxLines = 2)
    }

    /** Makes a chapter's name open the list; the chapters either side are a custom action away. */
    @Composable
    fun chapterLink(modifier: Modifier = Modifier): Modifier {
        val label = stringResource(R.string.chapters)
        val before = stringResource(R.string.previous_chapter)
        val after = stringResource(R.string.next_chapter)
        return modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onChapters).semantics {
            customActions = listOfNotNull(
                CustomAccessibilityAction(before) { stepChapter(-1); true },
                if (chapterIndex < chapters.lastIndex) CustomAccessibilityAction(after) { stepChapter(1); true } else null)
        }
    }

    /** Back goes to the start of this chapter, or the one before when it has only just begun. */
    private fun stepChapter(by: Int) {
        val now = chapterIndex
        val to = when {
            by > 0 -> now + 1
            now > 0 && position() - chapters[now].startMs < CHAPTER_RESTART_MS -> now - 1
            else -> now
        }
        chapters.getOrNull(to.coerceAtLeast(0))?.let { player.seekTo(it.startMs) }
    }

    /** The seek bar. */
    @Composable
    fun Seek(modifier: Modifier = Modifier) {
        val duration = durationMs
        val pieces = remember(chapters, duration) {
            if (duration <= 0 || chapters.size < 2) listOf(SeekChapter(0f, ""))
            else chapters.map { SeekChapter((it.startMs.toFloat() / duration).coerceIn(0f, 1f), it.title) }
        }
        AppSeekBar(
            position = { if (duration > 0) position().toFloat() / duration else null }, label = stringResource(R.string.seek),
            onCommit = onSeek, modifier = modifier, enabled = canSeek,
            positionLabel = { clockTime((it * duration).toLong()) }, interactionKey = seekKey,
            onPreviewChange = onPreview, playing = moving, onTouchChange = onScrubbing, levels = levels, chapters = pieces,
        )
    }

    /** Skip back, play, skip forward. Always left to right, like time itself. [whole] has the speed at its start and the next episode at its end. */
    @Composable
    fun Transport(modifier: Modifier = Modifier, whole: Boolean = false) = AppTransport(
        playing = showPause, toggleLabel = stringResource(if (showPause) R.string.pause else R.string.play), onToggle = onToggle,
        enabled = canPlay, modifier = modifier,
        before = LabeledAction(pluralStringResource(R.plurals.skip_back, back.seconds, back.seconds), back.onClick, back.enabled,
            icon = { PlatformSkipSign(back.seconds, forward = false) }),
        after = LabeledAction(pluralStringResource(R.plurals.skip_forward, forward.seconds, forward.seconds), forward.onClick, forward.enabled,
            icon = { PlatformSkipSign(forward.seconds, forward = true) }),
        leading = if (!whole) null else speedAction().let { LabeledAction(it.label, it.onClick, icon = {
            AppStyledText(it.value.orEmpty(), Modemade.tokens.typography.label.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }) },
        trailing = if (!whole) null else LabeledAction(stringResource(R.string.next_episode), onNext, hasNext, icon = { AppSymbol(UiSymbol.Next) }))

    /** Back to the cover. */
    fun closeView() = setView(PlayerView.Cover)

    @Composable
    fun Transcript(modifier: Modifier = Modifier) = transcript(modifier)

    @Composable
    fun Queue(modifier: Modifier = Modifier) = Column(modifier, content = queue)

    @Composable
    fun ChapterList(modifier: Modifier = Modifier) = Column(modifier, content = chapterList)
}

/** Within this long of a chapter's start, back a chapter goes to the one before. */
private const val CHAPTER_RESTART_MS = 3_000L

/** Two decimals only where they're needed: "1.0", "1.25", "2.0". */
fun formatSpeed(speed: Float): String = speedFormat.format(speed)

private val speedFormat = DecimalFormat("0.0#")
