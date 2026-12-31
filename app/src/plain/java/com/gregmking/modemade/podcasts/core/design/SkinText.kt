package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.gregmking.modemade.design.api.Modemade

/** Text this app has that the shared styles don't name. Anything else uses `Modemade.tokens.typography`. */
internal object SkinText {
    /** Whose page this is, in its bar or over an episode. */
    val name: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.section
    /** The title of an episode in a row of Up next or Downloads, as in the lists of episodes. */
    val rowName: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.body
    /** An episode's title on its own page. */
    val episode: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.headline
    /** On a button across the page. */
    val button: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.label
    /** A few small words over or under something. */
    val tag: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.label
    /** Where an episode is, in a heading. */
    val clock: TextStyle @Composable @ReadOnlyComposable get() = Modemade.tokens.typography.numeric
}

/** Behind a row in a sheet, or a field to type in. */
internal val SheetRowColor: Color @Composable @ReadOnlyComposable get() = Modemade.tokens.colors.row
