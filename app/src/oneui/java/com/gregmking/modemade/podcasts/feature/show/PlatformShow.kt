package com.gregmking.modemade.podcasts.feature.show

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppActionPair
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalPageTop
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.count

/** The show's cover, its name and who makes it, in the middle, then two buttons and what it says it is. Last, how many episodes follow and in which order. */
@Composable
internal fun PlatformShowHead(parts: ShowHeadParts) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(Modifier.fillMaxWidth().padding(top = LocalPageTop.current + 6.dp).padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Artwork(parts.pictureUrl, 168.dp, title = parts.title)
        AppStyledText(parts.title, type.display.copy(fontSize = 26.sp, lineHeight = 32.sp), parts.titleModifier.padding(top = 16.dp), align = TextAlign.Center)
        parts.author?.let { AppStyledText(it, type.label.copy(fontWeight = FontWeight.Medium), align = TextAlign.Center, maxLines = 2) }
        parts.kind?.let { AppStyledText(it, type.supporting, Modifier.padding(top = 3.dp), c.secondaryText, align = TextAlign.Center) }
        val follow = LabeledAction(parts.followLabel, parts.onFollow, icon = { AppSymbol(if (parts.following) UiSymbol.Check else UiSymbol.Add) })
        val play = parts.play?.copy(icon = { AppSymbol(if (parts.playing) UiSymbol.Pause else UiSymbol.Play) })
        AppActionPair(play ?: follow, if (play == null) null else follow, Modifier.padding(top = 16.dp))
        parts.about?.let {
            BasicText(it, Modifier.padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = parts.onAbout).padding(8.dp), maxLines = 3, overflow = TextOverflow.Ellipsis,
                style = type.supporting.copy(fontSize = 15.sp, lineHeight = 22.sp, color = c.secondaryText, textAlign = TextAlign.Center))
        }
        if (parts.listed > 0) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppStyledText(count(R.plurals.episode_count, parts.listed), type.section, Modifier.weight(1f).semantics { heading() }, c.secondaryText)
            // The sign alone doesn't say which way it is.
            val order = stringResource(if (parts.oldestFirst) R.string.sort_oldest else R.string.newest_first)
            AppIconButton(UiSymbol.Sort, stringResource(R.string.sort_order), parts.onOrder, Modifier.semantics { stateDescription = order })
        }
    }
}

@Composable
internal fun PlatformShowAction(symbol: UiSymbol, label: String, @Suppress("UNUSED_PARAMETER") pictureUrl: String?, onClick: () -> Unit) = AppIconButton(symbol, label, onClick)
