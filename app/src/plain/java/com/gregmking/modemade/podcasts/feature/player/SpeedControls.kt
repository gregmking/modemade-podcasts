package com.gregmking.modemade.podcasts.feature.player

import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppSeekBar
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.AppToggle
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.podcasts.core.ui.SkinIconAction
import com.gregmking.modemade.podcasts.core.ui.SkinToggleAction
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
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
    val resources = LocalResources.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AppText(stringResource(R.string.playback_speed), Modifier.weight(1f).padding(start = Modemade.tokens.spacing.textInset).semantics { heading() }, role = TextRole.Title)
            AppButton(stringResource(R.string.reset), { haptics(UiHaptic.Press); set(1f) }, kind = ButtonKind.Text, enabled = shown != 1f)
        }
        AppText(stringResource(R.string.speed_value, formatSpeed(shown)), Modifier.align(Alignment.CenterHorizontally)
            .semantics { liveRegion = LiveRegionMode.Polite }, role = TextRole.Display)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinIconAction(AppIcons.Remove, stringResource(R.string.slower), { haptics(UiHaptic.Select); set(shown - .1f) }, enabled = shown > MIN_SPEED)
            AppSeekBar(position = { (shown - MIN_SPEED) / (MAX_SPEED - MIN_SPEED) }, label = stringResource(R.string.playback_speed),
                onCommit = { set(MIN_SPEED + it * (MAX_SPEED - MIN_SPEED)) },
                modifier = Modifier.weight(1f),
                positionLabel = { resources.getString(R.string.speed_value, formatSpeed(MIN_SPEED + it * (MAX_SPEED - MIN_SPEED))) },
                onPreviewChange = { fraction ->
                    if (fraction == null) shown = committed
                    else {
                        val stepped = ((MIN_SPEED + fraction * (MAX_SPEED - MIN_SPEED)) * 20).roundToInt() / 20f
                        if ((stepped * 10).roundToInt() != (shown * 10).roundToInt()) haptics(UiHaptic.ScrubTick)
                        shown = stepped.coerceIn(MIN_SPEED, MAX_SPEED)
                    }
                })
            SkinIconAction(AppIcons.Add, stringResource(R.string.faster), { haptics(UiHaptic.Select); set(shown + .1f) }, enabled = shown < MAX_SPEED)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Presets.forEach { preset ->
                SkinToggleAction(formatSpeed(preset), kotlin.math.abs(shown - preset) < .01f, { haptics(UiHaptic.Select); set(preset) }, choice = true)
            }
        }
        AppListGroup {
            AppToggle(stringResource(R.string.trim_silence), trimSilence, onTrimSilence,
                detail = stringResource(R.string.trim_silence_summary), groupPosition = GroupPosition(0, 2))
            AppToggle(stringResource(R.string.enhance_dialogue), enhanceDialogue, onEnhanceDialogue,
                detail = stringResource(R.string.enhance_dialogue_summary), groupPosition = GroupPosition(1, 2))
        }
    }
}
