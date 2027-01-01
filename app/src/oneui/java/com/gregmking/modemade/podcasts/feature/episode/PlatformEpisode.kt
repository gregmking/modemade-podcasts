package com.gregmking.modemade.podcasts.feature.episode

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppActionPair
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.oneui.oneUiAccentInk
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.EpisodeInset
import com.gregmking.modemade.podcasts.core.ui.Artwork

/** The cover, the name and whose it is, in the middle, then two buttons. */
@Composable
internal fun PlatformEpisodeHead(parts: EpisodeHeadParts) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = EpisodeInset).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Artwork(parts.item.imageUrl, 124.dp, shape = RoundedCornerShape(20.dp), title = parts.item.showTitle)
        AppStyledText(parts.item.episode.title, type.display.copy(fontSize = 24.sp, lineHeight = 30.sp), Modifier.padding(top = 16.dp).semantics { heading() }, align = TextAlign.Center)
        AppStyledText(parts.item.showTitle, type.label, Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.go_to_show), onClick = parts.onShow)
            .heightIn(min = 32.dp).padding(horizontal = 12.dp, vertical = 5.dp), oneUiAccentInk, align = TextAlign.Center)
        // What's left is on the button, until that says Pause.
        AppStyledText(parts.details.filter { parts.playing || it != parts.left }.joinToString(", "), type.supporting, color = c.secondaryText, align = TextAlign.Center)
        val play = LabeledAction(if (parts.playing) parts.play.label else parts.left ?: parts.play.label, parts.play.onClick, icon = { AppSymbol(if (parts.playing) UiSymbol.Pause else UiSymbol.Play) }, hint = parts.play.label)
        AppActionPair(play, parts.queue?.let { LabeledAction(it.label, it.onClick, icon = { AppSymbol(UiSymbol.UpNext) }) }, Modifier.padding(top = 16.dp))
    }
}

/** What can be read, and what can be kept, in one card. [note] says where the transcript is from. */
@Composable
internal fun PlatformTranscriptRow(title: String, note: String?, modifier: Modifier, download: EpisodeDownload?, onClick: () -> Unit) = Column(modifier) {
    val rows = if (download == null) 1 else 2
    AppListRow(title, subtitle = note, onClick = onClick, leading = { AppSymbol(UiSymbol.Lyrics) }, groupPosition = GroupPosition(0, rows))
    if (download != null) AppListRow(download.label, subtitle = download.detail, onClick = download.onClick, groupPosition = GroupPosition(1, 2),
        leading = { if (download.progress != null) AppBusyMark(progress = download.progress, size = 24.dp) else AppSymbol(UiSymbol.Download) })
}
