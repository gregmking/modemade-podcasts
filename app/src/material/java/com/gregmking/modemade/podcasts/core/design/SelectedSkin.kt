package com.gregmking.modemade.podcasts.core.design

import androidx.annotation.DrawableRes
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiSkin
import com.gregmking.modemade.design.material.MaterialSkin

internal val SelectedSkin: UiSkin = MaterialSkin

/** Whether Settings offers wallpaper colors, for a skin that has its own otherwise. */
internal const val OFFERS_WALLPAPER_COLORS = false

/** The corners of a card that isn't a row. */
internal val CardCorner = 28.dp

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

/** Where an episode page's words start inside its margins, how far its two buttons reach past them, and where its show notes start. */
internal val EpisodeInset = 12.dp
internal val EpisodeButtonsReach = 0.dp
internal val EpisodeNotesInset = 16.dp

/** Beside Your listening. */
@DrawableRes
internal fun listeningIcon(recapReady: Boolean): Int = if (recapReady) AppIcons.Recap else AppIcons.Insights
