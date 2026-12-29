package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.gregmking.modemade.podcasts.core.design.SegmentInnerCorner
import com.gregmking.modemade.podcasts.core.design.SegmentOuterCorner
import com.gregmking.modemade.podcasts.core.design.listItem

/** Segmented list item colours on the grouped-list fill, or [container] (sheets). */
@Composable
fun segmentedColors(container: Color = MaterialTheme.colorScheme.listItem): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = container, disabledContainerColor = container)

/** The resting shape of item [index] of [count]. */
internal fun segmentShape(index: Int, count: Int): Shape {
    val top = if (index == 0) SegmentOuterCorner else SegmentInnerCorner
    val bottom = if (index == count - 1) SegmentOuterCorner else SegmentInnerCorner
    return RoundedCornerShape(top, top, bottom, bottom)
}
