package com.gregmking.modemade.podcasts.feature.player

import com.gregmking.modemade.podcasts.core.ui.belowStatusBar
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.design.material.lobed
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.playback.SleepArgs
import kotlin.math.abs

/** A moon that wanes as the timer runs, over the lengths to choose from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlatformSleepPanel(parts: PodcastPlayerParts, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.belowStatusBar(), shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = Modemade.tokens.colors.page, contentColor = MaterialTheme.colorScheme.onSurface) {
        SleepChoices(parts.sleep, parts.onSleep)
    }
}

@Composable
internal fun SleepChoices(sleep: SleepState, onSleep: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val haptic = rememberUiHaptics()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.sleep_timer), Modifier.fillMaxWidth().semantics { heading() },
            style = type.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight(700)))
        Spacer(Modifier.height(16.dp))
        Moon(sleep.fraction, Modifier.size(256.dp))
        Column(Modifier.padding(top = 10.dp).sleepAnnouncement(sleep), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val minutes = sleep.minutesLeft
            Text(when {
                !sleep.on -> stringResource(R.string.sleep_not_set)
                minutes == null -> stringResource(if (sleep.timer.endOfChapter) R.string.sleep_after_this_chapter else R.string.sleep_after_this_episode)
                else -> pluralStringResource(R.plurals.sleep_minutes_left, minutes, minutes)
            }, style = type.headlineLarge.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight(740), letterSpacing = (-0.4).sp), textAlign = TextAlign.Center)
            Text(stringResource(if (sleep.on) R.string.sleep_moon else R.string.sleep_moon_off), textAlign = TextAlign.Center,
                style = type.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp), color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().height(48.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            sleep.choices.forEachIndexed { index, choice ->
                val on = sleep.chosen == choice
                val first by animateDpAsState(if (on || index == 0) 24.dp else 10.dp, Motion.component(), label = "chip-start")
                val last by animateDpAsState(if (on || index == sleep.choices.lastIndex) 24.dp else 10.dp, Motion.component(), label = "chip-end")
                Box(Modifier.weight(if (choice < 0) 1.8f else 1f).fillMaxHeight().clip(RoundedCornerShape(first.coerceAtLeast(0.dp), last.coerceAtLeast(0.dp), last.coerceAtLeast(0.dp), first.coerceAtLeast(0.dp)))
                    .background(if (on) scheme.primary else scheme.primaryContainer)
                    .selectable(on, role = Role.RadioButton) { haptic(UiHaptic.Select); onSleep(choice) }.sleepChoiceSpoken(choice), contentAlignment = Alignment.Center) {
                    Text(sleepChoiceLabel(choice), color = if (on) scheme.onPrimary else scheme.onPrimaryContainer, maxLines = 1,
                        style = type.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight(650)))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Words(R.string.turn_off_timer, sleep.on) { haptic(UiHaptic.Press); onSleep(SleepArgs.OFF) }
            if (sleep.offersEpisode) Words(R.string.end_of_episode, true) { haptic(UiHaptic.Select); onSleep(SleepArgs.END_OF_EPISODE) }
            else Words(R.string.sleep_add_five, sleep.timer.endsAt > 0) { haptic(UiHaptic.Press); onSleep(SleepArgs.EXTEND_FIVE) }
        }
    }
}

@Composable
private fun Words(label: Int, enabled: Boolean, onClick: () -> Unit) = TextButton(onClick, Modifier.height(48.dp), enabled) {
    Text(stringResource(label), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight(650)))
}

/** [lit] is how much of its face the moon still shows. With the timer off it's a full one. */
@Composable
private fun Moon(lit: Float, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.onSurface.luminance() > 0.5f
    val night = if (dark) scheme.primaryContainer else lerp(scheme.onPrimaryContainer, scheme.primary, 0.75f)
    val shade = lerp(night, if (dark) scheme.primary else scheme.primaryContainer, if (dark) 0.22f else 0.14f)
    val face by animateFloatAsState(lit, Motion.component(), label = "moon")
    Canvas(modifier) {
        val r = size.minDimension * 100 / 256
        val middle = Offset(size.width / 2, size.height / 2)
        drawPath(Path().apply { lobed(16, 0.022f, size.minDimension * 126 / 256, middle) }, night)
        drawCircle(shade, r, middle)
        val k = face.coerceIn(0f, 1f)
        if (k <= 0.005f) return@Canvas
        val x = r * (1 - 2 * k)
        rotate(-24f) {
            drawPath(Path().apply {
                arcTo(Rect(middle, r), -90f, 180f, true)
                // The edge of the shadow is half an ellipse, bulging one way before half and the other after.
                arcTo(Rect(Offset(middle.x - abs(x), middle.y - r), Size(abs(x) * 2, r * 2)), 90f, if (x > 0) -180f else 180f, false)
                close()
            }, MoonLight)
        }
    }
}

private val MoonLight = Color(0xFFFFE7A6)

internal fun Modifier.pressable(onClick: () -> Unit): Modifier = clickable(role = Role.Button, onClick = onClick)
