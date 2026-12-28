package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.selection.selectable
import com.gregmking.modemade.design.api.AppSwitch
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol

/** Semantic Nothing glyphs for the original app's existing action vocabulary. */
internal fun nothingGlyph(@DrawableRes icon: Int): UiSymbol? = when (icon) {
    AppIcons.Search -> UiSymbol.Search
    AppIcons.Settings -> UiSymbol.Settings
    AppIcons.ArrowBack -> UiSymbol.Back
    AppIcons.MoreVert -> UiSymbol.More
    AppIcons.Sort -> UiSymbol.Sort
    AppIcons.History -> UiSymbol.History
    AppIcons.HistoryFilled -> UiSymbol.HistorySelected
    AppIcons.Add -> UiSymbol.Add
    AppIcons.Bedtime, AppIcons.TimerOff -> UiSymbol.Timer
    AppIcons.ChevronRight -> UiSymbol.ChevronRight
    AppIcons.Info -> UiSymbol.Info
    AppIcons.Description, AppIcons.Transcript -> UiSymbol.Lyrics
    AppIcons.Check, AppIcons.CheckCircle, AppIcons.CheckCircleFilled -> UiSymbol.Check
    AppIcons.Remove -> UiSymbol.Remove
    AppIcons.Share -> UiSymbol.Share
    AppIcons.Delete, AppIcons.DeleteSweep -> UiSymbol.Delete
    AppIcons.OpenInNew -> UiSymbol.OpenLink
    AppIcons.RemoveFromQueue -> UiSymbol.QueueRemove
    AppIcons.DragHandle -> UiSymbol.DragHandle
    AppIcons.Sync -> UiSymbol.Refresh
    AppIcons.Fullscreen -> UiSymbol.Fullscreen
    AppIcons.FullscreenExit -> UiSymbol.FullscreenExit
    AppIcons.Close -> UiSymbol.Close
    AppIcons.KeyboardArrowDown -> UiSymbol.Down
    AppIcons.Headphones -> UiSymbol.Headphones
    AppIcons.MobileSpeaker -> UiSymbol.Output
    AppIcons.VolumeDown, AppIcons.VolumeUp -> UiSymbol.Volume
    AppIcons.VolumeOff -> UiSymbol.Muted
    AppIcons.GridView -> UiSymbol.Grid
    AppIcons.GridViewFilled, AppIcons.Podcasts -> UiSymbol.Shows
    AppIcons.ViewList -> UiSymbol.List
    AppIcons.PlayArrowFilled -> UiSymbol.Play
    AppIcons.PauseFilled -> UiSymbol.Pause
    AppIcons.SkipNextFilled -> UiSymbol.Next
    AppIcons.Download -> UiSymbol.Download
    AppIcons.Inbox -> UiSymbol.New
    AppIcons.InboxFilled -> UiSymbol.NewSelected
    AppIcons.SkipBack -> UiSymbol.SkipBack
    AppIcons.SkipForward -> UiSymbol.SkipForward
    AppIcons.Segment -> UiSymbol.Chapters
    AppIcons.Queue, AppIcons.PlaylistPlay -> UiSymbol.Queue
    AppIcons.AddToQueue -> UiSymbol.PlaylistsAdd
    AppIcons.Videocam -> UiSymbol.Video
    AppIcons.Bookmark -> UiSymbol.Bookmark
    AppIcons.BookmarkFilled -> UiSymbol.BookmarkFilled
    AppIcons.DownloadDone -> UiSymbol.Downloaded
    AppIcons.EnhanceDialogue -> UiSymbol.Equalizer
    AppIcons.CastConnected -> UiSymbol.Cast
    else -> null
}

/** Use shared Nothing glyphs when the API provides this semantic symbol. */
@Composable
internal fun NothingGlyph(@DrawableRes icon: Int, label: String? = null, modifier: Modifier = Modifier, fallbackInk: Color = Modemade.tokens.colors.onPage) {
    val glyph = nothingGlyph(icon)
    if (glyph != null) AppSymbol(glyph, label, modifier)
    else Icon(painterResource(icon), label, modifier, tint = fallbackInk)
}

/** Ordinary hardware-inspired circular control; explicit semantics and 48dp hit area. */
@Composable
internal fun NothingIconAction(
    @DrawableRes icon: Int, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
) {
    Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(CircleShape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }.alpha(if (enabled) 1f else .4f), contentAlignment = Alignment.Center) {
        NothingGlyph(icon, modifier = Modifier.size(24.dp))
    }
}

/** A neutral independent toggle, not a shape-morphing Material button. */
@Composable
internal fun NothingToggleAction(
    label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, iconOnly: Boolean = false,
    /** One of several where picking it unpicks the others, and is announced so. */
    choice: Boolean = false,
) {
    val tokens = Modemade.tokens
    val c = tokens.colors
    val ink = if (checked) c.onSelected else c.onRaised
    Row(modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(CircleShape)
        .background(if (checked) c.selected else c.raised)
        .then(if (choice) Modifier.selectable(checked, role = Role.RadioButton) { onCheckedChange(true) }
            else Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange))
        .then(if (iconOnly) Modifier.semantics { contentDescription = label } else Modifier)
        .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        // The original vector remains as fallback for a specialized glyph; selected ink must
        // stay explicit here, rather than using the surrounding page's content color.
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(20.dp), tint = ink)
        if (icon != null && !iconOnly) Spacer(Modifier.width(6.dp))
        if (!iconOnly) BasicText(label, style = tokens.typography.label.copy(color = ink))
    }
}

@Composable
internal fun NothingCheckSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?) = AppSwitch(checked, onCheckedChange)

/** Raised, round OS5 player/show toolbar control. Badge state stays distinct from click role. */
@Composable
internal fun NothingToolbarAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    symbol: UiSymbol? = null,
) {
    val c = Modemade.tokens.colors
    val active = checked == true
    val action = if (checked != null && onCheckedChange != null)
        Modifier.toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
    else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    Box(modifier.size(48.dp).alpha(if (enabled) 1f else .4f).clip(CircleShape)
        .background(if (active) c.raised else c.surface)
        .semantics {
            contentDescription = label
            if (checked != null && onCheckedChange == null) selected = checked
        }.then(action), contentAlignment = Alignment.Center) {
        if (symbol != null) AppSymbol(symbol, modifier = Modifier.size(22.dp))
        else NothingGlyph(icon, modifier = Modifier.size(22.dp))
        if (active) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(6.dp)
            .background(c.accent, CircleShape))
    }
}

/** Chapter chooser retains the approved central glyph and its full accessible title. */
@Composable
internal fun NothingChapterPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = Modemade.tokens
    Row(modifier.heightIn(min = 48.dp).clip(CircleShape).background(tokens.colors.raised)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSymbol(UiSymbol.Chapters, modifier = Modifier.size(18.dp))
        BasicText(label, Modifier.weight(1f), style = tokens.typography.label.copy(color = tokens.colors.onRaised),
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
