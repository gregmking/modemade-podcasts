package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.AppListGroup
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.podcasts.core.design.IS_NOTHING_SKIN
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** One item of a [GroupedMenu]. */
class MenuAction(
    @param:StringRes val label: Int,
    /** None leaves its space empty, such as beside the options that aren't chosen. */
    @param:DrawableRes val icon: Int?,
    /** A second line under the label, such as a running timer. */
    val supporting: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit,
)

/**
 * A Material 3 Expressive menu: each of [groups] is a [DropdownMenuGroup], set apart by
 * [MenuDefaults.GroupSpacing], with items shaped by their place in the group. Empty groups are
 * left out. Picking an item closes the menu, then runs its action.
 */
@Composable
fun GroupedMenu(expanded: Boolean, onDismissRequest: () -> Unit, groups: List<List<MenuAction>>) {
    if (IS_NOTHING_SKIN) {
        if (expanded) Dialog(onDismissRequest = onDismissRequest,
            properties = DialogProperties(usePlatformDefaultWidth = false)) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                val height = maxHeight * .86f
                Box(Modifier.matchParentSize().clickable(onClick = onDismissRequest))
                AppSurface(Modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth().heightIn(max = height)) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                        groups.filter { it.isNotEmpty() }.forEachIndexed { index, items ->
                            if (index != 0) Spacer(Modifier.height(8.dp))
                            AppListGroup {
                                items.forEachIndexed { i, item ->
                                    val leading: (@Composable () -> Unit)? = item.icon?.let { icon -> { NothingGlyph(icon) } }
                                    AppListRow(stringResource(item.label), groupPosition = GroupPosition(i, items.size),
                                        leading = leading, supportingContent = item.supporting,
                                        onClick = { onDismissRequest(); item.onClick() })
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }
    // Scrolls when the window is too short for every item, such as a phone in landscape.
    DropdownMenuPopup(expanded, onDismissRequest, modifier = Modifier.verticalScroll(rememberScrollState())) {
        val shown = groups.filter { it.isNotEmpty() }
        shown.forEachIndexed { g, items ->
            if (g > 0) Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(g, shown.size)) {
                items.forEachIndexed { i, item ->
                    DropdownMenuItem(
                        onClick = { onDismissRequest(); item.onClick() },
                        text = { Text(stringResource(item.label)) },
                        shape = MenuDefaults.itemShape(i, items.size).shape,
                        leadingIcon = { if (item.icon != null) Icon(painterResource(item.icon), contentDescription = null) else Spacer(Modifier.size(24.dp)) },
                        supportingText = item.supporting,
                    )
                }
            }
        }
    }
}
