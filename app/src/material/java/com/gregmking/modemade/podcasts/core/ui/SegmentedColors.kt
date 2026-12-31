package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.gregmking.modemade.podcasts.core.design.listItem

/** Segmented list item colours on the grouped-list fill, or [container] (sheets). */
@Composable
internal fun segmentedColors(container: Color = MaterialTheme.colorScheme.listItem): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = container, disabledContainerColor = container)
