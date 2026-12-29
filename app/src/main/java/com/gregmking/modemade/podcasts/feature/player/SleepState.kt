package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import android.text.format.DateFormat
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.db.ChapterEntity
import com.gregmking.modemade.podcasts.playback.SleepArgs
import com.gregmking.modemade.podcasts.playback.SleepTimer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/** The sleep timer as the player shows it. [leftMs] and [ofMs] are null when nothing says how long is left. */
internal data class SleepState(val timer: SleepTimer, val leftMs: Long?, val ofMs: Long?, val chapters: Boolean) {
    val on get() = timer.on
    /** Which of [choices] is in effect. */
    val chosen get() = when {
        timer.endOfChapter -> SleepArgs.END_OF_CHAPTER
        timer.endOfEpisode -> SleepArgs.END_OF_EPISODE
        timer.endsAt > 0 -> (timer.lengthMs / 60_000).toInt()
        else -> null
    }
    /** Counted up, so a timer just set to 30 says 30. */
    val minutesLeft get() = leftMs?.let { ((it + 59_999) / 60_000).toInt() }
    val minutesOf get() = ofMs?.let { ((it + 59_999) / 60_000).toInt() }
    /** How much of the timer is left, 0 to 1. */
    val fraction get() = if (leftMs == null || ofMs == null || ofMs <= 0) 1f else (leftMs.toFloat() / ofMs).coerceIn(0f, 1f)
    /** The lengths offered, then the end of the chapter, or of the episode when it has none. */
    val choices get() = listOf(5, 15, 30, 45, lastChoice)
    /** Offered in words beside them, when it isn't one of them already. */
    val offersEpisode get() = chapters && timer.endsAt == 0L && !timer.endOfEpisode
    private val lastChoice get() = if (chapters) SleepArgs.END_OF_CHAPTER else SleepArgs.END_OF_EPISODE
}

/** What a sleep timer button says. */
@Composable
internal fun sleepChoiceLabel(choice: Int): String = when (choice) {
    SleepArgs.END_OF_CHAPTER -> stringResource(R.string.sleep_chapter)
    SleepArgs.END_OF_EPISODE -> stringResource(R.string.sleep_episode)
    else -> choice.toString()
}

/** The same, read out in full. */
@Composable
internal fun Modifier.sleepChoiceSpoken(choice: Int): Modifier {
    val words = when (choice) {
        SleepArgs.END_OF_CHAPTER -> stringResource(R.string.chapter_end)
        SleepArgs.END_OF_EPISODE -> stringResource(R.string.end_of_episode)
        else -> pluralStringResource(R.plurals.minutes, choice, choice)
    }
    return semantics { contentDescription = words }
}

/** Follows the timer second by second while it runs. */
@Composable
internal fun rememberSleepState(timer: SleepTimer, chapters: List<ChapterEntity>, position: () -> Long, durationMs: Long, speed: Float): SleepState {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var at by remember { mutableLongStateOf(0L) }
    val latest by rememberUpdatedState(position)
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(timer, lifecycle) {
        if (timer.on) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                at = latest()
                delay(1_000)
            }
        }
    }
    if (!timer.on) return SleepState(timer, null, null, chapters.size > 1)
    if (timer.endsAt > 0) return SleepState(timer, (timer.endsAt - now).coerceAtLeast(0), timer.lengthMs.takeIf { it > 0 }, chapters.size > 1)
    // Until a place in the episode: how long that takes at this speed.
    val index = if (timer.endOfChapter) chapters.indexOfLast { it.startMs <= at } else -1
    val from = chapters.getOrNull(index)?.startMs ?: 0L
    val to = if (timer.endOfChapter) chapters.getOrNull(index + 1)?.startMs ?: durationMs else durationMs
    if (to <= from) return SleepState(timer, null, null, chapters.size > 1)
    fun lasts(ms: Long) = (ms.coerceAtLeast(0) / speed.coerceAtLeast(0.1f)).toLong()
    return SleepState(timer, lasts(to - at), lasts(to - from), chapters.size > 1)
}

/** Says when playback will stop once each time that changes, instead of every second. */
@Composable
internal fun Modifier.sleepAnnouncement(sleep: SleepState): Modifier {
    val timer = sleep.timer
    val words = when {
        timer.endsAt > 0L -> stringResource(R.string.sleep_stops_at, DateFormat.getTimeFormat(LocalContext.current).format(timer.endsAt))
        timer.endOfChapter -> stringResource(R.string.sleep_after_this_chapter)
        timer.endOfEpisode -> stringResource(R.string.sleep_after_this_episode)
        else -> stringResource(R.string.sleep_timer_summary)
    }
    return clearAndSetSemantics {
        liveRegion = LiveRegionMode.Polite
        contentDescription = words
    }
}
