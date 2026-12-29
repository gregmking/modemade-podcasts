package com.gregmking.modemade.podcasts.feature.show

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppActionPair
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalPageTop
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.material.CoverCorner
import com.gregmking.modemade.design.material.MaterialCoverHead
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.IconButton

/** The cover with the show's name beside it, then what to do with it. */
@Composable
internal fun PlatformShowHead(parts: ShowHeadParts) = Column(Modifier.padding(top = LocalPageTop.current + 8.dp, bottom = 8.dp), Arrangement.spacedBy(12.dp)) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    MaterialCoverHead(parts.title, { side -> Artwork(parts.pictureUrl, side, shape = RoundedCornerShape(CoverCorner), title = parts.title) }, titleModifier = parts.titleModifier,
        lines = { parts.byline?.let { Text(it, color = quiet, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis) } }) {
        val follow = LabeledAction(parts.followLabel, parts.onFollow, icon = { AppSymbol(if (parts.following) UiSymbol.Check else UiSymbol.Add) })
        val play = parts.play?.let { LabeledAction(it.label, it.onClick, it.enabled, { AppSymbol(if (parts.playing) UiSymbol.Pause else UiSymbol.Play) }) }
        AppActionPair(play ?: follow, follow.takeIf { play != null })
    }
    // Before you follow it, a few words on what it is.
    if (!parts.following && parts.about != null) Text(parts.about, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = parts.onAbout)
        .padding(8.dp), color = quiet, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
}

/** A button in the bar over the page. */
@Composable
internal fun PlatformShowAction(symbol: UiSymbol, label: String, @Suppress("UNUSED_PARAMETER") pictureUrl: String?, onClick: () -> Unit) =
    IconButton(onClick) { AppSymbol(symbol, label) }
