package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppActionPair
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.design.material.MaterialSheet
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.playback.SleepArgs

@Composable
internal fun PlatformSleepPanel(parts: PodcastPlayerParts, onDismiss: () -> Unit) = MaterialSheet(stringResource(R.string.sleep_timer), onDismiss) {
    SleepChoices(parts.sleep, parts.onSleep)
}

/** The lengths to choose from, then what's left of the one that's running. */
@Composable
internal fun SleepChoices(sleep: SleepState, onSleep: (Int) -> Unit) {
    val haptic = rememberUiHaptics()
    val choices = sleep.choices.dropLast(1) + 60 + sleep.choices.last()
    val columns = if (LocalDensity.current.fontScale >= 1.3f) 2 else 3
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.sleep_moon_off), Modifier.padding(start = 8.dp, bottom = 4.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
            choices.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    row.forEach { choice -> SleepChoice(choice, sleep.chosen == choice, Modifier.weight(1f)) { haptic(UiHaptic.Select); onSleep(choice) } }
                }
            }
        }
        val minutes = sleep.minutesLeft
        if (sleep.on) Text(when {
            minutes == null -> stringResource(if (sleep.timer.endOfChapter) R.string.sleep_after_this_chapter else R.string.sleep_after_this_episode)
            else -> pluralStringResource(R.plurals.sleep_minutes_left, minutes, minutes)
        }, Modifier.padding(horizontal = 8.dp, vertical = 12.dp).sleepAnnouncement(sleep), style = MaterialTheme.typography.titleMedium)
        if (sleep.on) AppActionPair(LabeledAction(stringResource(R.string.turn_off_timer), { haptic(UiHaptic.Press); onSleep(SleepArgs.OFF) }),
            when {
                sleep.offersEpisode -> LabeledAction(stringResource(R.string.end_of_episode), { haptic(UiHaptic.Select); onSleep(SleepArgs.END_OF_EPISODE) })
                sleep.timer.endsAt > 0 -> LabeledAction(stringResource(R.string.sleep_add_five), { haptic(UiHaptic.Press); onSleep(SleepArgs.EXTEND_FIVE) })
                else -> null
            })
        else if (sleep.offersEpisode) AppButton(stringResource(R.string.end_of_episode), { haptic(UiHaptic.Select); onSleep(SleepArgs.END_OF_EPISODE) }, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
    }
}

@Composable
private fun SleepChoice(choice: Int, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (on) 28.dp else 16.dp, Motion.component(), label = "choice-corner")
    Box(modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(if (on) scheme.primary else scheme.surfaceContainerHighest)
        .selectable(on, role = Role.RadioButton, onClick = onClick).sleepChoiceSpoken(choice).padding(horizontal = 8.dp), Alignment.Center) {
        Text(when (choice) {
            SleepArgs.END_OF_CHAPTER -> stringResource(R.string.chapter_end)
            SleepArgs.END_OF_EPISODE -> stringResource(R.string.end_of_episode)
            60 -> stringResource(R.string.running_time_hours, 1)
            else -> stringResource(R.string.running_time_minutes, choice)
        }, color = if (on) scheme.onPrimary else scheme.onSurface, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
    }
}
