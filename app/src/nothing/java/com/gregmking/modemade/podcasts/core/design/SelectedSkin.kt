package com.gregmking.modemade.podcasts.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiSkin
import com.gregmking.modemade.design.nothing.NothingSkin

internal val SelectedSkin: UiSkin = NothingSkin

/**
 * Whether this skin keeps the Material 3 screens this app came with. A skin that doesn't gets the ones made of
 * modemade-ui's components, so that is the choice for any new skin.
 */
internal const val MATERIAL_SCREENS = false

/** Rows are lines on paper: no corners, and nothing between them but a hairline. */
internal val SegmentOuterCorner = 0.dp
internal val SegmentInnerCorner = 0.dp
internal val SegmentLooseCorner = 0.dp
internal val SegmentGap = 0.dp

/** Space beside the rows of a list, and beside those of a show's page. */
internal val PageSide = 24.dp
internal val ShowSide = 24.dp

/** Covers are cut square, with only the sharpness taken off. */
@Suppress("UNUSED_PARAMETER")
internal fun artCorner(size: Dp): Dp = 2.dp
