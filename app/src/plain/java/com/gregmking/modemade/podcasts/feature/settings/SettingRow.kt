package com.gregmking.modemade.podcasts.feature.settings

import com.gregmking.modemade.podcasts.core.design.PlatformWays
import com.gregmking.modemade.design.api.AppBusyMark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppSettingBadge
import com.gregmking.modemade.design.api.AppToggle
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.SettingTone
import com.gregmking.modemade.podcasts.core.ui.SkinGlyph

/** A settings row built from the shared pieces. With [checked] the whole row is one switch, which vibrates by itself. */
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
    /** While it's being done, a sign of that stands at the end, as these rows have no icons. [progress] fills it if that's known. */
    busy: Boolean = false,
    progress: (() -> Float)? = null,
) {
    val leading: (@Composable () -> Unit)? = icon?.takeIf { PlatformWays.settingSigns }?.let { drawable -> { AppSettingBadge(tone) { SkinGlyph(drawable) } } }
    val pos = GroupPosition(index, count)
    val gap = Modifier.padding(bottom = if (index < count - 1) SegmentGap else 0.dp)
    if (checked == null) {
        AppListRow(
            title = title,
            modifier = gap,
            subtitle = subtitle,
            leading = leading,
            trailing = if (busy) ({ AppBusyMark(progress = progress, size = 20.dp) }) else trailing.takeIf { PlatformWays.settingSigns || icon == null },
            groupPosition = pos,
            onClick = onClick,
        )
    } else {
        AppToggle(
            label = title,
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = gap,
            detail = subtitle,
            groupPosition = pos,
            leading = leading,
        )
    }
}
