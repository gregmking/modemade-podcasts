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

/** Corners and gaps of this app's own grouped rows, the same as in the skin's tokens. */
internal val SegmentOuterCorner = 12.dp
internal val SegmentInnerCorner = 0.dp
internal val SegmentGap = 1.dp

/** Covers are cut square, with only the sharpness taken off. */
@Suppress("UNUSED_PARAMETER")
internal fun artCorner(size: Dp): Dp = 2.dp
