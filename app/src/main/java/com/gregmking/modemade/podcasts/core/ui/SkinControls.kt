package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.gregmking.modemade.podcasts.core.design.IS_NOTHING_SKIN
import androidx.compose.material3.AlertDialog as M3AlertDialog
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.FilledIconButton as M3FilledIconButton
import androidx.compose.material3.FilledTonalButton as M3FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton as M3FilledTonalIconButton
import androidx.compose.material3.FilterChip as M3FilterChip
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.IconToggleButton as M3IconToggleButton
import androidx.compose.material3.LoadingIndicator as M3LoadingIndicator
import androidx.compose.material3.TextButton as M3TextButton

/*
 * The app's ordinary controls, under Material's names so that a screen reads the same in either
 * skin. Pixel draws the Material control. Nothing draws a flat, quiet one: round, no shape
 * morphing, and red kept for what is current rather than for every action.
 */

/** Content on a control: its ink, for icons and text that name no color. */
@Composable
private fun Ink(color: Color, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalContentColor provides color.takeOrElse { LocalContentColor.current }, content = content)

@Composable
private fun NothingRound(modifier: Modifier, enabled: Boolean, container: Color, ink: Color, action: Modifier, content: @Composable BoxScope.() -> Unit) =
    Ink(ink) {
        Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).alpha(if (enabled) 1f else 0.4f).clip(CircleShape)
            .background(container.takeOrElse { Color.Transparent }).then(action), contentAlignment = Alignment.Center, content = content)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(), colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit) {
    if (IS_NOTHING_SKIN) NothingRound(modifier, enabled, colors.containerColor, colors.contentColor,
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
    else M3IconButton(onClick, shapes, modifier, enabled, colors, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconToggleButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconToggleButtonShapes = IconButtonDefaults.toggleableShapes(),
    colors: IconToggleButtonColors = IconButtonDefaults.iconToggleButtonColors(), content: @Composable () -> Unit) {
    if (IS_NOTHING_SKIN) NothingRound(modifier, enabled, if (checked) colors.checkedContainerColor else colors.containerColor,
        // Its icon already changes; the default checked color here would be red.
        if (checked && colors.checkedContentColor != MaterialTheme.colorScheme.primary) colors.checkedContentColor else MaterialTheme.colorScheme.onSurface,
        Modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)) { content() }
    else M3IconToggleButton(checked, onCheckedChange, shapes, modifier, enabled, colors, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(), colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    content: @Composable () -> Unit) {
    if (IS_NOTHING_SKIN) NothingRound(modifier, enabled, colors.containerColor, colors.contentColor,
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
    else M3FilledTonalIconButton(onClick, shapes, modifier, enabled, colors, content = content)
}

@Composable
fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = IconButtonDefaults.filledShape,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(), interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    if (IS_NOTHING_SKIN) {
        val c = Modemade.tokens.colors
        val red = colors.containerColor == c.accent
        NothingRound(modifier, enabled, if (red) c.onPage else colors.containerColor, if (red) c.page else colors.contentColor,
            Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
    } else M3FilledIconButton(onClick, modifier, enabled, shape, colors, interactionSource, content)
}

@Composable
private fun NothingWords(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, container: Color, ink: Color, padding: PaddingValues,
    content: @Composable RowScope.() -> Unit) = NothingRound(modifier, enabled, container, ink,
    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
    ProvideTextStyle(MaterialTheme.typography.labelLarge) {
        Row(Modifier.padding(padding), Arrangement.Center, Alignment.CenterVertically, content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    content: @Composable RowScope.() -> Unit) {
    if (IS_NOTHING_SKIN) NothingWords(onClick, modifier, enabled, Color.Transparent, LocalContentColor.current, PaddingValues(horizontal = 12.dp, vertical = 8.dp), content)
    else M3TextButton(onClick, shapes, modifier, enabled, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    colors: ButtonColors? = null, contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) {
    if (IS_NOTHING_SKIN) {
        val c = Modemade.tokens.colors
        NothingWords(onClick, modifier, enabled, colors?.containerColor ?: c.selected, colors?.contentColor ?: c.onSelected, contentPadding, content)
    } else M3Button(onClick, shapes, modifier, enabled, colors ?: ButtonDefaults.buttonColors(), contentPadding = contentPadding,
        interactionSource = interactionSource, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    colors: ButtonColors? = null, contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) {
    if (IS_NOTHING_SKIN) {
        val c = Modemade.tokens.colors
        NothingWords(onClick, modifier, enabled, colors?.containerColor ?: c.raised, colors?.contentColor ?: c.onRaised, contentPadding, content)
    } else M3FilledTonalButton(onClick, shapes, modifier, enabled, colors ?: ButtonDefaults.filledTonalButtonColors(), contentPadding = contentPadding,
        interactionSource = interactionSource, content = content)
}

@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties()) {
    if (IS_NOTHING_SKIN) Dialog(onDismissRequest, properties) {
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
    } else M3AlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, title = title, text = text, properties = properties)
}

/** One of several choices, such as a season. */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, leadingIcon: (@Composable () -> Unit)? = null) {
    if (IS_NOTHING_SKIN) {
        val c = Modemade.tokens.colors
        // Which one is chosen shows in its fill, so it needs no check mark.
        NothingRound(modifier, true, if (selected) c.selected else c.raised, if (selected) c.onSelected else c.onRaised,
            Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { Box(Modifier.padding(horizontal = 16.dp)) { label() } }
        }
    } else M3FilterChip(selected, onClick, label, modifier, leadingIcon = leadingIcon)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier, color: Color = LoadingIndicatorDefaults.indicatorColor) {
    if (!IS_NOTHING_SKIN) { M3LoadingIndicator(modifier, color); return }
    val c = Modemade.tokens.colors
    val ink = if (color == c.accent) c.onPage else color
    val turn by rememberInfiniteTransition(label = "loading").animateFloat(0f, 360f, infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "turn")
    Canvas(modifier.sizeIn(minWidth = 24.dp, minHeight = 24.dp).size(36.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
        val stroke = Stroke(size.minDimension * 0.07f, cap = StrokeCap.Round)
        val inset = stroke.width / 2
        val box = Size(size.width - stroke.width, size.height - stroke.width)
        drawArc(ink.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), box, style = stroke)
        drawArc(ink, turn - 90f, 80f, false, Offset(inset, inset), box, style = stroke)
    }
}
