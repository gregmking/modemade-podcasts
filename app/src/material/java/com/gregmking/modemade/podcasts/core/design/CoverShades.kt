package com.gregmking.modemade.podcasts.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct

/** Light and deep shades of a cover's own color, for the cards and headers that are filled with it. */
@Immutable
internal class CoverShades(seed: Int, accentSeed: Int?, dark: Boolean) {
    private val from = Hct.fromInt(seed)
    private val other = accentSeed?.let(Hct::fromInt) ?: Hct.from(from.hue + 60, from.chroma, 50.0)

    /** A card on the page. */
    val field = shade(24.0, if (dark) 30.0 else 80.0)
    val onField = shade(20.0, if (dark) 92.0 else 15.0)
    val onFieldQuiet = shade(16.0, if (dark) 80.0 else 27.0)
    /** What to press on that card. */
    val strong = shade(30.0, if (dark) 80.0 else 36.0)
    val onStrong = if (dark) shade(20.0, 15.0) else Color.White

    /** The top of a show's page, the same by day and by night. */
    val deep = shade(38.0, 22.0)
    val onDeepQuiet = shade(16.0, 89.0)
    val raised = shade(48.0, 43.0)
    /** The cover's other color, for what matters most there. */
    val accent = Color(Hct.from(other.hue, other.chroma.coerceIn(20.0, 48.0), 90.0).toInt())
    val onAccent = Color(Hct.from(other.hue, other.chroma.coerceAtMost(20.0), 12.0).toInt())

    private fun shade(chroma: Double, tone: Double) = Color(Hct.from(from.hue, minOf(from.chroma, chroma), tone).toInt())
}

/** The shades of the cover at [url], or of the app's own color until it is known, or when it has none. */
@Composable
internal fun rememberCoverShades(url: String?): CoverShades {
    val look = rememberCoverLook(url)
    val scheme = MaterialTheme.colorScheme
    val seed = look?.seed ?: scheme.primary.toArgb()
    val accent = if (look?.seed != null) look.accent else scheme.tertiary.toArgb()
    val dark = scheme.isDark
    return remember(seed, accent, dark) { CoverShades(seed, accent, dark) }
}
