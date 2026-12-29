package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppPanel
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.design.nothing.off
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.playback.SleepArgs
import kotlin.math.ceil

/** The same page, over a window without room for it in place. */
@Composable
internal fun PlatformSleepPanel(parts: PodcastPlayerParts, onDismiss: () -> Unit) = AppPanel(onDismiss, stringResource(R.string.close)) {
    SleepPage(parts, Modifier.heightIn(max = 560.dp).padding(horizontal = 24.dp, vertical = 16.dp))
}

/** A dot for every minute. The ones gone by shrink away, and the last one is red. */
@Composable
internal fun SleepPage(parts: PodcastPlayerParts, modifier: Modifier) = Column(modifier) {
    val type = Modemade.tokens.typography
    val colors = Modemade.tokens.colors
    val sleep = parts.sleep
    val haptic = rememberUiHaptics()
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        AppStyledText(stringResource(R.string.sleep_short), type.hero, Modifier.weight(1f).semantics { heading() }, maxLines = 1)
        if (sleep.offersEpisode) AppButton(stringResource(R.string.end_of_episode), { parts.onSleep(SleepArgs.END_OF_EPISODE) }, kind = ButtonKind.Text)
        if (sleep.timer.endsAt > 0) AppButton(stringResource(R.string.sleep_add_five_short), { parts.onSleep(SleepArgs.EXTEND_FIVE) }, kind = ButtonKind.Text)
        if (sleep.on) AppButton(stringResource(R.string.turn_off_timer), { parts.onSleep(SleepArgs.OFF) }, kind = ButtonKind.Text)
    }
    Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(112.dp).sleepAnnouncement(sleep), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        AppStyledText(sleep.minutesLeft?.toString() ?: stringResource(if (sleep.on) R.string.sleep_on else R.string.sleep_off),
            type.readout.copy(fontSize = 128.sp, lineHeight = 112.sp, letterSpacing = (-9).sp), Modifier.offset(x = (-4).dp), maxLines = 1, spill = true)
        val of = sleep.minutesOf
        if (sleep.minutesLeft != null) AppStyledText(if (of == null) stringResource(R.string.min_left) else stringResource(R.string.min_left_of, of), type.numeric,
            Modifier.padding(bottom = 12.dp), colors.secondaryText, maxLines = 1)
    }
    Minutes(sleep, Modifier.weight(1f, fill = false).fillMaxWidth().padding(top = 40.dp).heightIn(max = 240.dp).height(240.dp))
    Box(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
        sleep.choices.forEach { choice ->
            val on = sleep.chosen == choice
            Box(Modifier.width(if (choice < 0) 78.dp else 60.dp).height(48.dp).clip(CircleShape).background(if (on) colors.selected else colors.raised)
                .selectable(on, role = Role.RadioButton) { haptic(UiHaptic.Select); parts.onSleep(choice) }.sleepChoiceSpoken(choice), contentAlignment = Alignment.Center) {
                AppStyledText(sleepChoiceLabel(choice), if (choice < 0) type.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    else type.numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = if (on) colors.onSelected else colors.onRaised, maxLines = 1)
            }
        }
    }
    Box(Modifier.height(4.dp))
}

@Composable
private fun Minutes(sleep: SleepState, modifier: Modifier) {
    val colors = Modemade.tokens.colors
    val total = (sleep.minutesOf ?: 30).coerceAtLeast(1)
    // More than an hour gets a dot for every few minutes, so they always fit.
    val each = ceil(total / 60f).toInt()
    val count = ceil(total / each.toFloat()).toInt()
    val left = if (!sleep.on) 0 else ceil((sleep.minutesLeft ?: total) / each.toFloat()).toInt()
    val columns = when { count <= 30 -> 6; count <= 45 -> 9; else -> 12 }
    Canvas(modifier) {
        val radius = 15.dp.toPx() * if (columns == 6) 1f else if (columns == 9) 0.72f else 0.56f
        val across = (size.width - radius * 2) / (columns - 1)
        val rows = ceil(count / columns.toFloat()).toInt()
        val down = minOf(52.dp.toPx(), (size.height - radius * 2) / (rows - 1).coerceAtLeast(1))
        for (k in 0 until count) {
            val at = Offset(radius + k % columns * across, radius + k / columns * down)
            val gone = k < count - left
            drawCircle(if (gone) colors.off else if (k == count - 1) colors.now else colors.onPage, if (gone) radius / 3 else radius, at)
        }
    }
}
