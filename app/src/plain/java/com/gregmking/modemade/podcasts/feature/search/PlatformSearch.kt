package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.podcasts.core.ui.SkinIconAction
import com.gregmking.modemade.podcasts.core.ui.SkinToggleAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.MutableState

/** Search is a page of its own that opens at once. */
@Stable
class SearchDoor(private val opened: MutableState<Boolean>) {
    val isOpen: Boolean get() = opened.value
    suspend fun open() { opened.value = true }
    suspend fun close() { opened.value = false }
}

@Composable
internal fun rememberSearchDoor(): SearchDoor {
    val opened = rememberSaveable { mutableStateOf(false) }
    return remember(opened) { SearchDoor(opened) }
}

@Composable
internal fun PlatformSearchWindow(search: PodcastSearch, record: () -> Unit, results: @Composable () -> Unit) {
    if (search.expanded) SearchWindow(search, record, results)
}

/** A field at the top of a full page, around the same live result and authentication renderer. */
@Composable
private fun SearchWindow(search: PodcastSearch, record: () -> Unit, results: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    val tokens = Modemade.tokens
    val hint = stringResource(R.string.search_hint)
    val close = { keyboard?.hide(); scope.launch { search.collapse() }; Unit }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        AppSurface(Modifier.fillMaxSize(), SurfaceTone.Page) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkinIconAction(AppIcons.ArrowBack, stringResource(R.string.back), close)
                    Row(Modifier.weight(1f).heightIn(min = 52.dp).clip(CircleShape)
                        .background(tokens.colors.raised).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            state = search.field,
                            modifier = Modifier.weight(1f).focusRequester(requester).semantics { contentDescription = hint },
                            textStyle = tokens.typography.body.copy(color = tokens.colors.onPage),
                            cursorBrush = SolidColor(tokens.colors.accent),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            onKeyboardAction = { record(); keyboard?.hide() },
                            decorator = { inner -> Box { if (search.field.text.isEmpty()) AppText(hint, tone = TextTone.Secondary, maxLines = 1); inner() } },
                        )
                        if (search.field.text.isNotEmpty()) SkinIconAction(AppIcons.Close, stringResource(R.string.clear), { search.field.clearText() })
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) { results() }
            }
        }
        LaunchedEffect(Unit) {
            // Reopening a prior result list should not bring the keyboard back. An explicit
            // tap/shortcut asks for focus; the back-to-results path leaves it alone.
            if (search.requestKeyboard) {
                search.requestKeyboard = false
                requester.requestFocus()
                keyboard?.show()
            }
        }
    }
}

/** Follows a show found in search, or stops following it. */
@Composable
internal fun FollowToggle(followed: Boolean, onChange: (Boolean) -> Unit) = SkinToggleAction(
    label = stringResource(if (followed) R.string.following else R.string.follow), checked = followed, onCheckedChange = onChange,
    icon = if (followed) AppIcons.Check else AppIcons.Add, iconOnly = true,
)
