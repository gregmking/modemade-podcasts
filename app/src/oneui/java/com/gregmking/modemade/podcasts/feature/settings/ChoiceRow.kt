package com.gregmking.modemade.podcasts.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.oneui.OneUiMenu
import com.gregmking.modemade.design.oneui.OneUiMenuItem

/** What is chosen stands at the end of the row, and a tap shows the rest. */
@Composable
internal fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, position: GroupPosition) {
    var open by remember { mutableStateOf(false) }
    AppListRow(title, groupPosition = position, onClick = { open = true }, trailing = {
        Box {
            AppStyledText(options.getOrNull(selected).orEmpty(), Modemade.tokens.typography.supporting, color = Modemade.tokens.colors.accent, maxLines = 1)
            if (open) OneUiMenu(listOf(options.mapIndexed { i, name -> OneUiMenuItem(name, { open = false; onSelect(i) }, i == selected) }), { open = false })
        }
    })
}
