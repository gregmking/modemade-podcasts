package com.gregmking.modemade.podcasts.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct

/** Light and deep shades of a cover's own color, for the cards that are filled with it. */
@Immutable
internal class CoverShades(seed: Int, dark: Boolean) {
    private val from = Hct.fromInt(seed)

    /** A card on the page. */
    val field = shade(24.0, if (dark) 30.0 else 80.0)
    val onField = shade(20.0, if (dark) 92.0 else 15.0)
    val onFieldQuiet = shade(16.0, if (dark) 80.0 else 27.0)
    /** What to press on that card. */
    val strong = shade(30.0, if (dark) 80.0 else 36.0)
    val onStrong = if (dark) shade(20.0, 15.0) else Color.White

    private fun shade(chroma: Double, tone: Double) = Color(Hct.from(from.hue, minOf(from.chroma, chroma), tone).toInt())
}

/** The shades of the cover at [url], or of the app's own color until it is known, or when it has none. */
@Composable
internal fun rememberCoverShades(url: String?): CoverShades {
    val look = rememberCoverLook(url)
    val scheme = MaterialTheme.colorScheme
    val seed = look?.seed ?: scheme.primary.toArgb()
    val dark = scheme.isDark
    return remember(seed, dark) { CoverShades(seed, dark) }
}
