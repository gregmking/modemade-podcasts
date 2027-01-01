package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.GroupPosition

/** Small ways in which a skin's pages differ. Each skin has its own as `PlatformWays`; what stands here is what most of them do. */
internal class PodcastWays(
    /** New has a heading for each day. The episode you left off in then stands in its day, and not at the top. */
    val newByDay: Boolean = false,
    /** What is done most with a show or an episode has its place in the page, and the rest is behind More. */
    val toolsInPage: Boolean = false,
    /** The mini player skips by seconds, and not to the next episode. */
    val skipsInMini: Boolean = false,
    /** Settings have an icon before their names, and a sign at the end of those that lead somewhere. */
    val settingSigns: Boolean = true,
    /** Who speaks in a transcript is in the accent. */
    val accentSpeakers: Boolean = true,
    /** Between two short facts in one line. */
    val between: String = " · ",
    /** A setting with a few choices. Without this, they are buttons under its name. */
    val choiceRow: (@Composable (title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, position: GroupPosition) -> Unit)? = null,
)
