package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import com.gregmking.modemade.podcasts.core.design.SegmentInnerCorner
import com.gregmking.modemade.podcasts.core.design.SegmentOuterCorner

/** The resting shape of item [index] of [count]. */
internal fun segmentShape(index: Int, count: Int): Shape {
    val top = if (index == 0) SegmentOuterCorner else SegmentInnerCorner
    val bottom = if (index == count - 1) SegmentOuterCorner else SegmentInnerCorner
    return RoundedCornerShape(top, top, bottom, bottom)
}
