package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.design.oneui.OneUiMenu
import com.gregmking.modemade.design.oneui.OneUiMenuItem

/** A menu over the button that opened it, its [groups] set apart. Empty groups are left out. Picking an item closes the menu, then runs its action. */
@Composable
fun GroupedMenu(expanded: Boolean, onDismissRequest: () -> Unit, groups: List<List<MenuAction>>) {
    if (expanded) OneUiMenu(menuItems(groups, onDismissRequest), onDismissRequest)
}

/** Words alone. A sign only says which of a few is chosen. */
@Composable
internal fun menuItems(groups: List<List<MenuAction>>, close: () -> Unit): List<List<OneUiMenuItem>> = groups.map { group ->
    group.map { item ->
        OneUiMenuItem(stringResource(item.label), { close(); item.onClick() },
            selected = when (item.icon) { AppIcons.Check -> true; null -> false; else -> null },
            removes = item.icon == AppIcons.Delete || item.icon == AppIcons.DeleteSweep, toggles = item.toggles)
    }
}
