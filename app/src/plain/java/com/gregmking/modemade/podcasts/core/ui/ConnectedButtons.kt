package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.AppActionPair
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/** The skin's pair of page actions, the main one filled. Without a [secondary], the main action has the row to itself. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedButtons(primary: ConnectedButton, secondary: ConnectedButton?, modifier: Modifier = Modifier) {
    // The shared pair gives each tap its one vibration.
    val c = Modemade.tokens.colors
    AppActionPair(
        LabeledAction(primary.label, primary.onClick,
            icon = { SkinGlyph(primary.icon, fallbackInk = c.onSelected) }),
        secondary?.let { button -> LabeledAction(button.label, button.onClick,
            icon = { SkinGlyph(button.icon, fallbackInk = c.onRaised) }) },
        modifier,
    )
}
