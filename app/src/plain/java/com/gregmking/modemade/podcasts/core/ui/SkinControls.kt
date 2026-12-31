package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.gregmking.modemade.design.api.AppBusyMark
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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

/*
 * The app's ordinary controls, under Material's names so that a screen reads the same in any skin.
 * Flat and quiet, in the skin's own colors: round, no shape morphing, and the accent kept for what
 * is current rather than for every action.
 */

/** The ink of the control or card this is on, if it has one of its own. */
private val LocalInk = compositionLocalOf { Color.Unspecified }

/** The page's ink here: a button or a card gives what is on it one of its own. */
@Composable
internal fun currentInk(): Color = LocalInk.current.takeOrElse { Modemade.tokens.colors.onPage }

private val LocalTextStyle = compositionLocalOf<TextStyle?> { null }

/** Content on a control: its ink, for icons and text that name no color. */
@Composable
private fun Ink(color: Color, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalInk provides color.takeOrElse { currentInk() }, content = content)

/** The style of text in here that names none. */
@Composable
private fun Styled(style: TextStyle, content: @Composable () -> Unit) = CompositionLocalProvider(LocalTextStyle provides style, content = content)

@Composable
private fun inked(style: TextStyle?, color: Color, textAlign: TextAlign?): TextStyle {
    val own = style ?: LocalTextStyle.current ?: Modemade.tokens.typography.body
    return own.merge(color = color.takeOrElse { own.color.takeOrElse { currentInk() } }, textAlign = textAlign ?: TextAlign.Unspecified)
}

@Composable
fun Text(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle? = null,
    textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true) =
    BasicText(text, modifier, inked(style, color, textAlign), overflow = overflow, softWrap = softWrap, maxLines = maxLines)

/** Links that bring no look of their own, such as those in show notes, are underlined: the accent alone can be the ink's own color. */
@Composable
private fun linked(text: AnnotatedString): AnnotatedString {
    val accent = Modemade.tokens.colors.accent
    return remember(text, accent) {
        val styles = TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
        text.mapAnnotations { range ->
            val link = range.item
            if (link is LinkAnnotation.Url && link.styles == null) AnnotatedString.Range(link.copy(styles = styles), range.start, range.end, range.tag) else range
        }
    }
}

@Composable
fun Text(text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle? = null,
    textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true) =
    BasicText(linked(text), modifier, inked(style, color, textAlign), overflow = overflow, softWrap = softWrap, maxLines = maxLines)

@Composable
fun Icon(painter: Painter, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = currentInk()) =
    Image(painter, contentDescription, modifier, colorFilter = if (tint.isSpecified) ColorFilter.tint(tint) else null)

/** A flat card. Touches stop at it. */
@Composable
fun Surface(modifier: Modifier = Modifier, shape: Shape = RectangleShape, color: Color = Modemade.tokens.colors.page, content: @Composable () -> Unit) =
    Ink(Color.Unspecified) {
        Box(modifier.background(color, shape).clip(shape).semantics { isTraversalGroup = true }.pointerInput(Unit) {}, propagateMinConstraints = true) { content() }
    }

/** A surface to tap. */
@Composable
fun Surface(onClick: () -> Unit, modifier: Modifier = Modifier, shape: Shape = RectangleShape, color: Color = Modemade.tokens.colors.page,
    contentColor: Color = Color.Unspecified, content: @Composable () -> Unit) =
    Ink(contentColor) {
        Box(modifier.background(color, shape).clip(shape).clickable(role = Role.Button, onClick = onClick), propagateMinConstraints = true) { content() }
    }

@Composable
private fun SkinRound(modifier: Modifier, enabled: Boolean, container: Color, ink: Color, action: Modifier, content: @Composable BoxScope.() -> Unit) =
    Ink(ink) {
        Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).alpha(if (enabled) 1f else 0.4f).clip(CircleShape)
            .background(container.takeOrElse { Color.Transparent }).then(action), contentAlignment = Alignment.Center, content = content)
    }

@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, ink: Color = Color.Unspecified, content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, Color.Transparent, ink, Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
}

/** Whether it's on shows in its icon. */
@Composable
fun IconToggleButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, Color.Transparent, Modemade.tokens.colors.onPage,
        Modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)) { content() }
}

@Composable
fun FilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    container: Color = Modemade.tokens.colors.raised, ink: Color = Modemade.tokens.colors.onRaised, content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, container, ink, Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) { content() }
}

/** Always round here, so [shape] is for the skins that change it as it's pressed. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = CircleShape,
    container: Color = Modemade.tokens.colors.selected, ink: Color = Modemade.tokens.colors.onSelected, interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    SkinRound(modifier, enabled, container, ink, Modifier.clickable(interactionSource, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)) { content() }
}

@Composable
private fun SkinWords(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, container: Color, ink: Color, padding: PaddingValues,
    content: @Composable RowScope.() -> Unit) = SkinRound(modifier, enabled, container, ink,
    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
    Styled(Modemade.tokens.typography.label) {
        Row(Modifier.padding(padding), Arrangement.Center, Alignment.CenterVertically, content)
    }
}

@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    SkinWords(onClick, modifier, enabled, Color.Transparent, currentInk(), PaddingValues(horizontal = 12.dp, vertical = 8.dp), content)
}

@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val c = Modemade.tokens.colors
    SkinWords(onClick, modifier, enabled, c.selected, c.onSelected, ButtonPadding, content)
}

@Composable
fun FilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val c = Modemade.tokens.colors
    SkinWords(onClick, modifier, enabled, c.raised, c.onRaised, ButtonPadding, content)
}

private val ButtonPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)

@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties()) {
    Dialog(onDismissRequest, properties) {
        AppSurface(modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            Ink(Modemade.tokens.colors.onSurface) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Styled(Modemade.tokens.typography.headline) { Box(Modifier.semantics { heading() }) { title() } }
                    Styled(Modemade.tokens.typography.body) {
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
        Styled(Modemade.tokens.typography.label) { Box(Modifier.padding(horizontal = 16.dp)) { label() } }
    }
}

/** Dots like everything else that loads here. The words beside it, if any, say what for. */
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Box(modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }, contentAlignment = Alignment.Center) { AppBusyMark(size = 24.dp, color = color) }
}

/** How far a download is. Dots leave no room for a cross, so the button only says that it stops it. */
@Composable
fun DownloadMark(progress: Float, cancel: String) = AppBusyMark(label = cancel, progress = if (progress > 0f) ({ progress }) else null)
