package com.gregmking.modemade.podcasts.feature.settings

import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.podcasts.core.ui.SkinGlyph
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.design.listItem
import com.gregmking.modemade.podcasts.core.ui.CheckSwitch
import com.gregmking.modemade.podcasts.core.ui.segmentShape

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
) {
    if (checked == null) {
        val leading: (@Composable () -> Unit)? = icon?.let { drawable -> { SkinGlyph(drawable) } }
        AppListRow(title, subtitle = subtitle, leading = leading, trailing = trailing,
            groupPosition = GroupPosition(index, count), onClick = onClick)
    } else {
        Surface(shape = segmentShape(index, count), color = MaterialTheme.colorScheme.listItem,
            modifier = Modifier.fillMaxWidth().padding(bottom = SegmentGap)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (icon != null) SkinGlyph(icon)
                Column(Modifier.weight(1f)) {
                    AppText(title, role = TextRole.Body)
                    if (subtitle != null) AppText(subtitle, role = TextRole.Supporting,
                        tone = com.gregmking.modemade.design.api.TextTone.Secondary)
                }
                CheckSwitch(checked, null)
            }
        }
    }
}
