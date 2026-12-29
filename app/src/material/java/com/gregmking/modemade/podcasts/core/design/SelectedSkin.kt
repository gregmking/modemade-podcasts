package com.gregmking.modemade.podcasts.core.design

import androidx.compose.material3.ListItemDefaults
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

/** Corners and gaps of this app's own grouped rows, the same as in the skin's tokens. */
internal val SegmentOuterCorner = 16.dp
internal val SegmentInnerCorner = 4.dp
internal val SegmentGap = ListItemDefaults.SegmentedGap

/** Corners follow the size of the picture, up to the player's. */
internal fun artCorner(size: Dp): Dp = (size * 0.26f).coerceIn(10.dp, 40.dp)
