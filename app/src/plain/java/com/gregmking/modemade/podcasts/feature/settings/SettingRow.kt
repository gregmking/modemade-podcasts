package com.gregmking.modemade.podcasts.feature.settings

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppSettingBadge
import com.gregmking.modemade.design.api.AppToggle
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.SettingTone
import com.gregmking.modemade.podcasts.core.ui.SkinGlyph

/**
 * Skin-native Settings row for non-Material skins: uses shared Modemade hairline rows,
 * toggle controls, and monochrome circular icon rings with zero Material 3 surface leaks.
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
) {
    val leading: (@Composable () -> Unit)? = icon?.let { drawable -> { AppSettingBadge(tone) { SkinGlyph(drawable) } } }
    val pos = GroupPosition(index, count)
    if (checked == null) {
        AppListRow(
            title = title,
            subtitle = subtitle,
            leading = leading,
            trailing = trailing,
            groupPosition = pos,
            onClick = onClick,
        )
    } else {
        AppToggle(
            label = title,
            checked = checked,
            onCheckedChange = onCheckedChange,
            detail = subtitle,
            groupPosition = pos,
            leading = leading,
        )
    }
}
