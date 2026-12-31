package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.podcasts.core.ui.OptionButtons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion

/** One of a few short options, filling the row. The one being pressed widens. [descriptions] are what TalkBack reads for each, where its label alone isn't enough ("10"). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OptionButtons(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, descriptions: List<String>? = null) {
    val haptics = rememberUiHaptics()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        val sources = remember { List(options.size) { MutableInteractionSource() } }
        val pressed = sources.map { it.collectIsPressedAsState().value }
        val anyPressed = pressed.any { it }
        options.forEachIndexed { i, label ->
            val weight by animateFloatAsState(
                1f + when { pressed[i] -> 0.08f; anyPressed -> -0.04f; else -> 0f },
                Motion.component(),
                label = "option-weight",
            )
            ToggleButton(
                checked = i == selected,
                onCheckedChange = { if (i != selected) { haptics(UiHaptic.Select); onSelect(i) } },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                interactionSource = sources[i],
                // Unselected options sit on a tonal track so the group reads as one control.
                colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(weight).heightIn(min = 48.dp),
            ) {
                // Shrinks just enough to stay on one line at large text sizes.
                Text(
                    label,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = LocalTextStyle.current.fontSize),
                    modifier = descriptions?.get(i)?.let { d -> Modifier.semantics { contentDescription = d } } ?: Modifier,
                )
            }
        }
    }
}
