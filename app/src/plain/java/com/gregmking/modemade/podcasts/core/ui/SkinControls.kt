package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.AppBusyMark
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.IconToggleButtonColors
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.material3.AlertDialog as M3AlertDialog
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.FilledIconButton as M3FilledIconButton
import androidx.compose.material3.FilledTonalButton as M3FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton as M3FilledTonalIconButton
import androidx.compose.material3.FilterChip as M3FilterChip
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.IconToggleButton as M3IconToggleButton
import androidx.compose.material3.TextButton as M3TextButton

/*
 * The app's ordinary controls, under Material's names so that a screen reads the same in any skin.
 * Flat and quiet, in the skin's own colors: round, no shape morphing, and the accent kept for what
 * is current rather than for every action.
 */

/** Content on a control: its ink, for icons and text that name no color. */
@Composable
private fun Ink(color: Color, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalContentColor provides color.takeOrElse { LocalContentColor.current }, content = content)

@Composable
private fun SkinRound(modifier: Modifier, enabled: Boolean, container: Color, ink: Color, action: Modifier, content: @Composable BoxScope.() -> Unit) =
    Ink(ink) {
        Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).alpha(if (enabled) 1f else 0.4f).clip(CircleShape)
            .background(container.takeOrElse { Color.Transparent }).then(action), contentAlignment = Alignment.Center, content = content)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(), colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, colors.containerColor, colors.contentColor,
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconToggleButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconToggleButtonShapes = IconButtonDefaults.toggleableShapes(),
    colors: IconToggleButtonColors = IconButtonDefaults.iconToggleButtonColors(), content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, if (checked) colors.checkedContainerColor else colors.containerColor,
        // Its icon already changes; the default checked color here would be red.
        if (checked && colors.checkedContentColor != MaterialTheme.colorScheme.primary) colors.checkedContentColor else MaterialTheme.colorScheme.onSurface,
        Modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)) { content() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(), colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, colors.containerColor, colors.contentColor,
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
}

@Composable
fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = IconButtonDefaults.filledShape,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(), interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    val c = Modemade.tokens.colors
    val red = colors.containerColor == c.accent
    SkinRound(modifier, enabled, if (red) c.onPage else colors.containerColor, if (red) c.page else colors.contentColor,
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
}

@Composable
private fun SkinWords(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, container: Color, ink: Color, padding: PaddingValues,
    content: @Composable RowScope.() -> Unit) = SkinRound(modifier, enabled, container, ink,
    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
    ProvideTextStyle(MaterialTheme.typography.labelLarge) {
        Row(Modifier.padding(padding), Arrangement.Center, Alignment.CenterVertically, content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    content: @Composable RowScope.() -> Unit) {
    SkinWords(onClick, modifier, enabled, Color.Transparent, LocalContentColor.current, PaddingValues(horizontal = 12.dp, vertical = 8.dp), content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    colors: ButtonColors? = null, contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) {
    val c = Modemade.tokens.colors
    SkinWords(onClick, modifier, enabled, colors?.containerColor ?: c.selected, colors?.contentColor ?: c.onSelected, contentPadding, content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    colors: ButtonColors? = null, contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) {
    val c = Modemade.tokens.colors
    SkinWords(onClick, modifier, enabled, colors?.containerColor ?: c.raised, colors?.contentColor ?: c.onRaised, contentPadding, content)
}

@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties()) {
    Dialog(onDismissRequest, properties) {
        AppSurface(modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            Ink(Modemade.tokens.colors.onSurface) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProvideTextStyle(MaterialTheme.typography.headlineSmall) { Box(Modifier.semantics { heading() }) { title() } }
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { text() }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}

/** One of several choices, such as a season. */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, leadingIcon: (@Composable () -> Unit)? = null) {
    val c = Modemade.tokens.colors
    // Which one is chosen shows in its fill, so it needs no check mark.
    SkinRound(modifier, true, if (selected) c.selected else c.raised, if (selected) c.onSelected else c.onRaised,
        Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) { Box(Modifier.padding(horizontal = 16.dp)) { label() } }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier, color: Color = LoadingIndicatorDefaults.indicatorColor) {
    // Dots like everything else that loads here. The words beside it, if any, say what for.
    val ink = if (color == Modemade.tokens.colors.accent) Color.Unspecified else color
    Box(modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }, contentAlignment = Alignment.Center) { AppBusyMark(size = 24.dp, color = ink) }
}

/** What comes down when a list is pulled: dots that light as far as it's pulled, and then go round. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshIndicator(state: PullToRefreshState, refreshing: Boolean, modifier: Modifier = Modifier) = Box(modifier) {
    PullToRefreshDefaults.IndicatorBox(state, refreshing, containerColor = Modemade.tokens.colors.raised, elevation = 0.dp) {
        AppBusyMark(label = if (refreshing) stringResource(R.string.refreshing) else null, progress = if (refreshing) null else ({ state.distanceFraction }), size = 22.dp, color = Modemade.tokens.colors.onRaised)
    }
}

/** How far a download is. Dots leave no room for a cross, so the button only says that it stops it. */
@Composable
fun DownloadMark(progress: Float, cancel: String) = AppBusyMark(label = cancel, progress = if (progress > 0f) ({ progress }) else null)
