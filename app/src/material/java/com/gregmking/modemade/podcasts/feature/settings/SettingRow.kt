package com.gregmking.modemade.podcasts.feature.settings

import com.gregmking.modemade.design.api.AppBusyMark
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor
import com.gregmking.modemade.design.api.AppSettingBadge
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.SettingTone
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.CheckSwitch
import com.gregmking.modemade.podcasts.core.ui.segmentedColors

/**
 * Settings row: icon, title, subtitle, optional trailing control. With [checked]
 * the whole row is one switch (TalkBack reads it once, as a switch) and [onCheckedChange] runs.
 */
@Composable
internal fun SettingRow(
    icon: Int?,
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    onClick: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
    checked: Boolean? = null,
    onCheckedChange: (Boolean) -> Unit = {},
    tone: SettingTone = SettingTone.Accent,
    /** While it's being done, a sign of that takes the icon's place, filled by [progress] if that's known. */
    busy: Boolean = false,
    progress: (() -> Float)? = null,
) {
    val haptics = rememberUiHaptics()
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val colors = segmentedColors()
    val modifier = Modifier.fillMaxWidth().padding(bottom = SegmentGap)
    val leading: (@Composable () -> Unit)? = icon?.let { { AppSettingBadge(tone) {
        if (busy) AppBusyMark(progress = progress, size = 20.dp, color = LocalContentColor.current) else Icon(painterResource(it), contentDescription = null)
    } } }
    val supporting: (@Composable () -> Unit)? = subtitle?.let { { Text(it, style = MaterialTheme.typography.bodyMedium) } }
    val headline: @Composable () -> Unit = { Text(title, style = Modemade.tokens.typography.rowTitle) }
    when {
        checked != null -> SegmentedListItem(
            onClick = { haptics(UiHaptic.Select); onCheckedChange(!checked) },
            shapes = shapes,
            colors = colors,
            modifier = modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            },
            leadingContent = leading,
            supportingContent = supporting,
            trailingContent = { CheckSwitch(checked, null) },
            content = headline,
        )
        onClick != null -> SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = colors,
            modifier = modifier,
            leadingContent = leading,
            supportingContent = supporting,
            trailingContent = trailing,
            content = headline,
        )
        else -> SegmentedListItem(
            shapes = shapes,
            colors = colors,
            modifier = modifier,
            leadingContent = leading,
            supportingContent = supporting,
            trailingContent = trailing,
            content = headline,
        )
    }
}
