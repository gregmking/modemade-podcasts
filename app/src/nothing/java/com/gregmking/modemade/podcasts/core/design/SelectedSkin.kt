package com.gregmking.modemade.podcasts.core.design

import androidx.annotation.DrawableRes
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiSkin
import com.gregmking.modemade.design.nothing.NothingSkin

internal val SelectedSkin: UiSkin = NothingSkin

/** Whether Settings offers wallpaper colors, for a skin that has its own otherwise. */
internal const val OFFERS_WALLPAPER_COLORS = true

/** The corners of a card that isn't a row. */
internal val CardCorner = 16.dp

/** Rows share a card, cut by a thin gap. One pulled out of it has corners of its own. */
internal val SegmentOuterCorner = 16.dp
internal val SegmentInnerCorner = 4.dp
internal val SegmentLooseCorner = 16.dp
internal val SegmentGap = 1.dp

/** Space beside the rows of a list, and beside those of a show's page. */
internal val PageSide = 12.dp
internal val ShowSide = 12.dp

/** A large cover is rounded like a card, a small one half as much. */
internal fun artCorner(size: Dp): Dp = if (size >= 120.dp) 16.dp else 8.dp

/** Where an episode page's words start inside its margins, how far its two buttons reach past them, and where its show notes start. */
internal val EpisodeInset = 8.dp
internal val EpisodeButtonsReach = 8.dp
internal val EpisodeNotesInset = 8.dp

/** Beside Your listening. */
@DrawableRes
internal fun listeningIcon(@Suppress("UNUSED_PARAMETER") recapReady: Boolean): Int = AppIcons.History
