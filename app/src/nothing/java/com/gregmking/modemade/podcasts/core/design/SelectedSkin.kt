package com.gregmking.modemade.podcasts.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiSkin
import com.gregmking.modemade.design.nothing.NothingSkin

internal val SelectedSkin: UiSkin = NothingSkin

/** Whether Settings offers wallpaper colors, for a skin that has its own otherwise. */
internal const val OFFERS_WALLPAPER_COLORS = true

/** The corners of a card that isn't a row. */
internal val CardCorner = 16.dp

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
