package com.gregmking.modemade.podcasts.core.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.UiSkin
import com.gregmking.modemade.design.oneui.OneUiSkin
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.feature.settings.ChoiceRow

internal val SelectedSkin: UiSkin = OneUiSkin

/** The corners of a card that isn't a row. */
internal val CardCorner = 26.dp

/** Rows share a card, with a thin line between them. One pulled out of it has corners of its own. */
internal val SegmentOuterCorner = 26.dp
internal val SegmentInnerCorner = 0.dp
internal val SegmentLooseCorner = 26.dp
internal val SegmentGap = 0.dp

/** Space beside the rows of a list, and beside those of a show's page. */
internal val PageSide = 12.dp
internal val ShowSide = 12.dp

/** A quarter of a small cover. Large ones are rounded less. */
internal fun artCorner(size: Dp): Dp = if (size < 72.dp) size / 4 else (size * 0.13f).coerceIn(18.dp, 26.dp)

/** Where an episode page's words start inside its margins, how far its two buttons reach past them, and where its show notes start. */
internal val EpisodeInset = 12.dp
internal val EpisodeButtonsReach = 0.dp
internal val EpisodeNotesInset = 12.dp

/** Beside Your listening. */
@DrawableRes
internal fun listeningIcon(@Suppress("UNUSED_PARAMETER") recapReady: Boolean): Int = AppIcons.Insights

internal val PlatformWays = PodcastWays(newByDay = true, toolsInPage = true, skipsInMini = true, settingSigns = false, accentSpeakers = false, controlsAnswer = true, between = ", ",
    sidePlayer = SidePlayer(width = 384.dp, margin = 16.dp, shape = RoundedCornerShape(34.dp)),
    choiceRow = { title, options, selected, onSelect, position -> ChoiceRow(title, options, selected, onSelect, position) })
