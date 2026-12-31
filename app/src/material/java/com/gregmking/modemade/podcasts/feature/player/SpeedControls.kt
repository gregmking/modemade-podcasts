package com.gregmking.modemade.podcasts.feature.player

import com.gregmking.modemade.podcasts.core.design.SegmentGap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.gregmking.modemade.podcasts.core.ui.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import com.gregmking.modemade.podcasts.core.ui.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.CheckSwitch
import com.gregmking.modemade.podcasts.core.ui.segmentedColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SpeedControls(
    speed: Float,
    trimSilence: Boolean,
    onSpeed: (Float) -> Unit,
    onTrimSilence: (Boolean) -> Unit,
    enhanceDialogue: Boolean = false,
    onEnhanceDialogue: (Boolean) -> Unit = {},
) {
    val haptics = rememberUiHaptics()
    var shown by remember { mutableFloatStateOf(speed) }
    var committed by remember { mutableFloatStateOf(speed) }
    fun set(value: Float) {
        shown = ((value * 20).roundToInt() / 20f).coerceIn(MIN_SPEED, MAX_SPEED)
        committed = shown
        onSpeed(shown)
    }
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.playback_speed), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = { haptics(UiHaptic.Press); set(1f) }, enabled = shown != 1f) { Text(stringResource(R.string.reset)) }
        }
        Text(
            stringResource(R.string.speed_value, formatSpeed(shown)),
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepButton(AppIcons.Remove, R.string.slower, enabled = shown > MIN_SPEED) { haptics(UiHaptic.Select); set(shown - 0.1f) }
            val label = stringResource(R.string.playback_speed)
            Slider(
                value = shown,
                onValueChange = {
                    // Steps of 0.05, ticking as it passes each tenth.
                    val stepped = (it * 20).roundToInt() / 20f
                    if ((stepped * 10).roundToInt() != (shown * 10).roundToInt()) haptics(UiHaptic.ScrubTick)
                    shown = stepped
                },
                onValueChangeFinished = { onSpeed(shown) },
                valueRange = MIN_SPEED..MAX_SPEED,
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
            )
            StepButton(AppIcons.Add, R.string.faster, enabled = shown < MAX_SPEED) { haptics(UiHaptic.Select); set(shown + 0.1f) }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            Presets.forEachIndexed { i, preset ->
                ToggleButton(
                    checked = kotlin.math.abs(shown - preset) < 0.01f,
                    onCheckedChange = { haptics(UiHaptic.Select); set(preset) },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        Presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(formatSpeed(preset), maxLines = 1)
                }
            }
        }
        SegmentedListItem(
            onClick = { haptics(UiHaptic.Select); onTrimSilence(!trimSilence) },
            shapes = ListItemDefaults.segmentedShapes(0, 2),
            colors = segmentedColors(MaterialTheme.colorScheme.surfaceContainerHigh),
            leadingContent = { Icon(painterResource(AppIcons.TrimSilence), contentDescription = null) },
            supportingContent = { Text(stringResource(R.string.trim_silence_summary)) },
            trailingContent = { CheckSwitch(checked = trimSilence, onCheckedChange = null) },
            modifier = Modifier.padding(top = 24.dp, bottom = SegmentGap).semantics {
                role = Role.Switch
                toggleableState = ToggleableState(trimSilence)
            },
        ) {
            Text(stringResource(R.string.trim_silence), style = MaterialTheme.typography.titleMedium)
        }
        SegmentedListItem(
            onClick = { haptics(UiHaptic.Select); onEnhanceDialogue(!enhanceDialogue) },
            shapes = ListItemDefaults.segmentedShapes(1, 2),
            colors = segmentedColors(MaterialTheme.colorScheme.surfaceContainerHigh),
            leadingContent = { Icon(painterResource(AppIcons.EnhanceDialogue), contentDescription = null) },
            supportingContent = { Text(stringResource(R.string.enhance_dialogue_summary)) },
            trailingContent = { CheckSwitch(checked = enhanceDialogue, onCheckedChange = null) },
            modifier = Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(enhanceDialogue)
            },
        ) {
            Text(stringResource(R.string.enhance_dialogue), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Slower or Faster, beside the slider. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepButton(@DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(icon), contentDescription = stringResource(label))
    }
}
