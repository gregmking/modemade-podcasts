package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.GroupPosition
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** A menu in the skin's own panel, its [groups] set apart. Empty groups are left out. Picking an item closes the menu, then runs its action. */
@Composable
fun GroupedMenu(expanded: Boolean, onDismissRequest: () -> Unit, groups: List<List<MenuAction>>) {
    if (expanded) PlatformSheet(onDismissRequest) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            groups.filter { it.isNotEmpty() }.forEachIndexed { index, items ->
                if (index != 0) Spacer(Modifier.height(8.dp))
                AppListGroup {
                    items.forEachIndexed { i, item ->
                        val leading: (@Composable () -> Unit)? = item.icon?.let { icon -> { SkinGlyph(icon) } }
                        AppListRow(stringResource(item.label), groupPosition = GroupPosition(i, items.size),
                            leading = leading, supportingContent = item.supporting,
                            onClick = { onDismissRequest(); item.onClick() })
                    }
                }
            }
        }
    }
}
