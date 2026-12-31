package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics

/** One of a few short options, on as many lines as they need. [descriptions] are what TalkBack reads for each, where its label alone isn't enough ("10"). */
@Composable
internal fun OptionButtons(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, descriptions: List<String>? = null) {
    val haptics = rememberUiHaptics()
    FlowRow(modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            SkinToggleAction(label, i == selected, { if (i != selected) { haptics(UiHaptic.Select); onSelect(i) } },
                modifier = descriptions?.get(i)?.let { description ->
                    Modifier.semantics { contentDescription = description }
                } ?: Modifier, choice = true)
        }
    }
}
