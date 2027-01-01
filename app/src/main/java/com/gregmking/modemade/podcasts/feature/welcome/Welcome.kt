package com.gregmking.modemade.podcasts.feature.welcome

import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.podcasts.core.design.rememberTapHaptics
import com.gregmking.modemade.podcasts.core.ui.TextButton
import com.gregmking.modemade.design.api.decisions
import com.gregmking.modemade.design.api.AppStyledText
import androidx.compose.foundation.layout.RowScope
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.design.SkinText
import com.gregmking.modemade.podcasts.core.ui.Icon
import com.gregmking.modemade.podcasts.core.ui.Surface
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.podcasts.core.ui.currentInk
import com.gregmking.modemade.podcasts.feature.settings.importingLabel
import com.gregmking.modemade.podcasts.data.backup.TransferProgress
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.TextRole
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.gregmking.modemade.podcasts.core.ui.Button
import com.gregmking.modemade.podcasts.core.ui.FilledTonalButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.design.api.LocalUiMessages
import com.gregmking.modemade.design.api.AppMessageBar
import androidx.compose.runtime.CompositionLocalProvider

@HiltViewModel
class WelcomeViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    /** Null until read, so the welcome never flashes for someone who has seen it. */
    val welcomed: StateFlow<Boolean?> = settings.welcomed.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun done() { viewModelScope.launch { settings.setWelcomed() } }
}

/**
 * The first thing a new install shows: what Podcasts is, then two ways in, searching for a show
 * or bringing shows over from another app.
 */
@Composable
fun WelcomeScreen(
    importing: Boolean,
    onFindShow: () -> Unit,
    onImport: () -> Unit,
    /** Says why an import didn't work. The app's own messages are underneath. */
    messages: UiMessages = remember { UiMessages() },
    progress: TransferProgress? = null,
) {
    val haptics = rememberTapHaptics()
    Surface(color = Modemade.tokens.colors.page, modifier = Modifier.fillMaxSize()) {
        // Scrolls when the screen is short (landscape, large text), so the buttons are always reachable.
        // At least screen height, so on a normal screen the art still takes up all the spare room.
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val screen = maxHeight
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = screen)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 28.dp),
            ) {
                // Too short for the art (landscape on a phone): the words and buttons come first.
                if (screen >= MIN_HEIGHT_FOR_ART) {
                    PlatformWelcomeArt(Modifier.fillMaxWidth().weight(1f))
                } else Spacer(Modifier.height(24.dp))
                val centered = Modemade.decisions.centeredIntro
                if (centered) AppStyledText(stringResource(R.string.welcome_title), Modemade.tokens.typography.hero, Modifier.fillMaxWidth().semantics { heading() }, align = TextAlign.Center)
                else AppText(stringResource(R.string.welcome_title), Modifier.semantics { heading() }, role = TextRole.Display)
                Text(
                    stringResource(R.string.welcome_message),
                    style = Modemade.tokens.typography.body.copy(fontSize = 17.sp, lineHeight = 26.sp),
                    color = Modemade.tokens.colors.secondaryText,
                    textAlign = if (centered) TextAlign.Center else null,
                    modifier = Modifier.padding(top = 16.dp, bottom = 36.dp).then(if (centered) Modifier.fillMaxWidth() else Modifier),
                )
                if (centered) AppButton(stringResource(R.string.find_a_show), { haptics(UiHaptic.Press); onFindShow() }, Modifier.fillMaxWidth().heightIn(min = 56.dp))
                else Button(
                    onClick = { haptics(UiHaptic.Press); onFindShow() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.find_a_show), style = SkinText.button)
                }
                val import: @Composable RowScope.() -> Unit = {
                    if (importing) AppBusyMark(progress = progress?.let { { it.fraction } }, size = 22.dp, color = currentInk())
                    else Icon(painterResource(AppIcons.UploadFile), contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (importing) importingLabel(progress) else stringResource(R.string.welcome_import), style = SkinText.button)
                }
                val start = { haptics(UiHaptic.Press); onImport() }
                val place = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 56.dp)
                if (centered && importing) TextButton(start, place, enabled = false, content = import)
                else if (centered) AppButton(stringResource(R.string.welcome_import), start, place, kind = ButtonKind.Text)
                else FilledTonalButton(start, place, enabled = !importing, content = import)
                Text(
                    stringResource(R.string.welcome_import_summary),
                    style = Modemade.tokens.typography.caption,
                    color = Modemade.tokens.colors.secondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 16.dp),
                )
            }
            CompositionLocalProvider(LocalUiMessages provides messages) { AppMessageBar(stringResource(R.string.close), Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).widthIn(max = 560.dp)) }
        }
    }
}

private val MIN_HEIGHT_FOR_ART = 560.dp
