package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppSlider
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppToggle
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.R
import kotlin.math.roundToInt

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
    val type = Modemade.tokens.typography
    val ink = Modemade.tokens.colors.onSurface
    var shown by remember { mutableFloatStateOf(speed) }
    fun set(value: Float) {
        shown = ((value * 20).roundToInt() / 20f).coerceIn(MIN_SPEED, MAX_SPEED)
        onSpeed(shown)
    }
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AppStyledText(stringResource(R.string.playback_speed), type.headline, Modifier.weight(1f).semantics { heading() }, ink)
            AppButton(stringResource(R.string.reset), { haptics(UiHaptic.Press); set(1f) }, kind = ButtonKind.Text, enabled = shown != 1f)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Step(UiSymbol.Remove, stringResource(R.string.slower), shown > MIN_SPEED) { haptics(UiHaptic.Select); set(shown - .1f) }
            AppStyledText(stringResource(R.string.speed_value, formatSpeed(shown)), type.display.copy(fontSize = 36.sp, lineHeight = 44.sp, fontFeatureSettings = "tnum"),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, ink, maxLines = 1)
            Step(UiSymbol.Add, stringResource(R.string.faster), shown < MAX_SPEED) { haptics(UiHaptic.Select); set(shown + .1f) }
        }
        val said = stringResource(R.string.speed_value, formatSpeed(shown))
        AppSlider((shown - MIN_SPEED) / (MAX_SPEED - MIN_SPEED), stringResource(R.string.playback_speed), { fraction ->
            val before = shown
            set(MIN_SPEED + fraction * (MAX_SPEED - MIN_SPEED))
            if ((before * 10).roundToInt() != (shown * 10).roundToInt()) haptics(UiHaptic.ScrubTick)
        }, Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp).semantics { stateDescription = said })
        AppListGroup {
            AppToggle(stringResource(R.string.trim_silence), trimSilence, onTrimSilence,
                detail = stringResource(R.string.trim_silence_summary), groupPosition = GroupPosition(0, 2))
            AppToggle(stringResource(R.string.enhance_dialogue), enhanceDialogue, onEnhanceDialogue,
                detail = stringResource(R.string.enhance_dialogue_summary), groupPosition = GroupPosition(1, 2))
        }
    }
}

@Composable
private fun Step(symbol: UiSymbol, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Modemade.tokens.colors
    Box(Modifier.size(48.dp).clip(CircleShape).background(c.raised).clickable(enabled, role = Role.Button, onClick = onClick), Alignment.Center) {
        AppSymbol(symbol, label, Modifier.size(22.dp), if (enabled) c.onRaised else c.onRaised.copy(alpha = 0.38f))
    }
}
