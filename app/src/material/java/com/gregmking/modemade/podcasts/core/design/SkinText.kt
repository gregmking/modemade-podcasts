package com.gregmking.modemade.podcasts.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/** Text this app has that the shared styles don't name. Anything else uses `Modemade.tokens.typography`. */
internal object SkinText {
    /** Whose page this is, in its bar or over an episode. */
    val name: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleMedium
    /** The title of an episode in a row of Up next or Downloads. */
    val rowName: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleMedium
    /** An episode's title on its own page. */
    val episode: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.headlineSmall
    /** On a button across the page. */
    val button: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleMedium
    /** A few small words over or under something. */
    val tag: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium
    /** Where an episode is, in a heading. */
    val clock: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
}

/** Behind a row in a sheet, or a field to type in. */
internal val SheetRowColor: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHigh
