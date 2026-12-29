package com.gregmking.modemade.podcasts.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiSkin
import com.gregmking.modemade.design.material.MaterialSkin

internal val SelectedSkin: UiSkin = MaterialSkin

/**
 * Whether this skin keeps the Material 3 screens this app came with. A skin that doesn't gets the ones made of
 * modemade-ui's components, so that is the choice for any new skin.
 */
internal const val MATERIAL_SCREENS = true

/** Corners and gaps of this app's own grouped rows. A row that has come loose is rounded all the way round. */
internal val SegmentOuterCorner = 28.dp
internal val SegmentInnerCorner = 10.dp
internal val SegmentLooseCorner = 32.dp
internal val SegmentGap = 3.dp

/** Space beside the rows of a list, and beside those of a show's page. */
internal val PageSide = 16.dp
internal val ShowSide = 12.dp

/** Corners follow the size of the picture, up to the player's. */
internal fun artCorner(size: Dp): Dp = (size * 0.26f).coerceIn(10.dp, 40.dp)
