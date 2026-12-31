package com.gregmking.modemade.podcasts.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons

/**
 * Connected Audio / Video toggle for episodes that publish a video stream in their RSS feed.
 * Uses Material 3 Expressive connected toggle shapes matching the rest of Podcasts.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AudioVideoToggle(
    isVideo: Boolean,
    onSelectVideo: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberUiHaptics()
    val c = MaterialTheme.colorScheme
    val colors = ToggleButtonDefaults.colors(
        containerColor = c.surfaceContainerHighest,
        contentColor = c.onSurfaceVariant,
        checkedContainerColor = c.secondaryContainer,
        checkedContentColor = c.onSecondaryContainer,
    )
    Row(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToggleButton(
            checked = !isVideo,
            onCheckedChange = { if (isVideo) { haptics(UiHaptic.Select); onSelectVideo(false) } },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            colors = colors,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
        ) {
            Icon(painterResource(AppIcons.Headphones), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.mode_audio), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
        ToggleButton(
            checked = isVideo,
            onCheckedChange = { if (!isVideo) { haptics(UiHaptic.Select); onSelectVideo(true) } },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            colors = colors,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
        ) {
            Icon(painterResource(AppIcons.Videocam), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.mode_video), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
