package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.design.api.AppMessageBar
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalUiMessages
import com.gregmking.modemade.design.api.UiMessage
import com.gregmking.modemade.design.api.UiMessages
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics

/**
 * The app's snackbar host: Material's snackbar, which can be swiped off sideways in either
 * direction, as on the rest of Android, rather than waiting out its few seconds over the rows
 * underneath.
 */
@Composable
fun EarnestSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    SnackbarHost(state, modifier) { data ->
        // A fresh swipe state for each snackbar, so the next one doesn't arrive already swiped away.
        key(data) {
            SwipeToDismissBox(
                state = rememberSwipeToDismissBoxState(),
                backgroundContent = {},
                onDismiss = {
                    haptics.release()
                    data.dismiss()
                },
            ) {
                if (MATERIAL_SCREENS) Snackbar(data) else SharedSnackbar(data)
            }
        }
    }
}

/** The same message in the skin's own message bar. */
@Composable
private fun SharedSnackbar(data: SnackbarData) {
    val messages = remember(data) {
        UiMessages().apply {
            show(UiMessage(data.visuals.message, data.visuals.actionLabel?.let { LabeledAction(it, data::performAction) }))
        }
    }
    // The bar clears its message when it is closed. After its action, this does nothing.
    if (messages.current == null) LaunchedEffect(data) { data.dismiss() }
    CompositionLocalProvider(LocalUiMessages provides messages) { AppMessageBar(stringResource(R.string.close)) }
}

/** The app's one snackbar host, above the navigation bar, for short messages from any page. */
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState> { error("No SnackbarHostState provided") }
