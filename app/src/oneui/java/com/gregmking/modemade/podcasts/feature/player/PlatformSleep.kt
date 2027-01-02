package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppOptionRow
import com.gregmking.modemade.design.api.AppPanel
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.design.oneui.oneUiAccentInk
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.playback.SleepArgs

/** A list over the player. What is picked there takes effect at once. */
@Composable
internal fun PlatformSleepPanel(parts: PodcastPlayerParts, onDismiss: () -> Unit) = AppPanel(onDismiss, stringResource(R.string.close)) {
    val sleep = parts.sleep
    val haptic = rememberUiHaptics()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp).heightIn(min = 48.dp).sleepAnnouncement(sleep), verticalAlignment = Alignment.CenterVertically) {
            AppStyledText(stringResource(R.string.sleep_timer), Modemade.tokens.typography.headline, Modifier.weight(1f).semantics { heading() }, Modemade.tokens.colors.onSurface, maxLines = 1)
            sleep.minutesLeft?.let { AppStyledText(stringResource(R.string.running_time_minutes, it), Modemade.tokens.typography.label, color = oneUiAccentInk, maxLines = 1) }
            if (sleep.timer.endsAt > 0) AppButton(stringResource(R.string.sleep_add_five_short), { parts.onSleep(SleepArgs.EXTEND_FIVE) }, kind = ButtonKind.Text)
        }
        val choices = listOf(SleepArgs.OFF, 15, 30, 45, 60) + listOfNotNull(SleepArgs.END_OF_CHAPTER.takeIf { sleep.chapters }, SleepArgs.END_OF_EPISODE)
        Column(Modifier.selectableGroup()) {
            choices.forEachIndexed { i, choice ->
                AppOptionRow(when (choice) {
                    SleepArgs.OFF -> stringResource(R.string.sleep_off)
                    SleepArgs.END_OF_CHAPTER -> stringResource(R.string.chapter_end)
                    SleepArgs.END_OF_EPISODE -> stringResource(R.string.end_of_episode)
                    60 -> stringResource(R.string.one_hour)
                    else -> pluralStringResource(R.plurals.minutes, choice, choice)
                }, null, if (choice == SleepArgs.OFF) !sleep.on else sleep.chosen == choice, { haptic(UiHaptic.Select); parts.onSleep(choice) }, GroupPosition(i, choices.size))
            }
        }
    }
}
