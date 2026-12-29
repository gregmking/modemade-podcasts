package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.material3.SnackbarData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.design.api.AppMessageBar
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalUiMessages
import com.gregmking.modemade.design.api.UiMessage
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.podcasts.R

/** The same message in the skin's own message bar. */
@Composable
internal fun PlatformSnackbar(data: SnackbarData) {
    val messages = remember(data) {
        UiMessages().apply {
            show(UiMessage(data.visuals.message, data.visuals.actionLabel?.let { LabeledAction(it, data::performAction) }))
        }
    }
    // The bar clears its message when it is closed. After its action, this does nothing.
    if (messages.current == null) LaunchedEffect(data) { data.dismiss() }
    CompositionLocalProvider(LocalUiMessages provides messages) { AppMessageBar(stringResource(R.string.close)) }
}
