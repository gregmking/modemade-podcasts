package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.gregmking.modemade.podcasts.core.design.IS_NOTHING_SKIN
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.core.design.listItem

/*
 * Grouped lists use Material 3 Expressive's segmented list: SegmentedListItem with
 * ListItemDefaults.segmentedShapes (large outer corners on the group's ends, small ones between
 * items) and ListItemDefaults.SegmentedGap between items.
 */

/** Segmented list item colours on the grouped-list fill, or [container] (sheets). */
@Composable
fun segmentedColors(container: Color = MaterialTheme.colorScheme.listItem): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = container, disabledContainerColor = container)

/** The resting shape of item [index] of [count], for rows drawn without SegmentedListItem. */
@Composable
fun segmentShape(index: Int, count: Int): Shape {
    if (!IS_NOTHING_SKIN) return ListItemDefaults.segmentedShapes(index, count).shape
    val radius = Modemade.tokens.shapes.groupOuter
    return RoundedCornerShape(
        topStart = if (index == 0) radius else 0.dp,
        topEnd = if (index == 0) radius else 0.dp,
        bottomEnd = if (index == count - 1) radius else 0.dp,
        bottomStart = if (index == count - 1) radius else 0.dp,
    )
}

/**
 * The corner radii segmentedShapes gives with the default shape scale (large on a group's ends,
 * extra small between items), for rows that animate between the two.
 */
val SegmentOuterCorner = if (IS_NOTHING_SKIN) 12.dp else 16.dp
val SegmentInnerCorner = if (IS_NOTHING_SKIN) 0.dp else 4.dp

/** The space below each item of a group. */
val SegmentGap = if (IS_NOTHING_SKIN) 1.dp else ListItemDefaults.SegmentedGap
