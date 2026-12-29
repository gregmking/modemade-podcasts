package com.gregmking.modemade.podcasts.core.design

import android.graphics.Bitmap
import androidx.core.graphics.scale
import com.materialkolor.hct.Hct
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import kotlin.math.abs

/** Cover colors: one seed color per artwork, picked the way Android picks wallpaper colors (Celebi quantizer + Score). */
object CoverColors {
    /** The cover's seed color, or null for covers with no usable color (grey, black, white). */
    fun seed(bitmap: Bitmap): Int? = Score.score(colors(bitmap), 1, NO_COLOR, true).first().takeIf { it != NO_COLOR }

    /** The color that stands out most from [seed], by how much there is of it and how far around the wheel it is. */
    fun accent(bitmap: Bitmap, seed: Int): Int? {
        val hue = Hct.fromInt(seed).hue
        val colors = colors(bitmap).map { (color, count) -> Triple(color, Hct.fromInt(color), count) }
        val all = colors.sumOf { it.third.toDouble() }
        return colors.filter { (_, c, _) -> c.chroma >= 24 && 180 - abs(abs(c.hue - hue) - 180) >= 45 }
            .groupBy { (_, c, _) -> (c.hue / 30).toInt() }.values
            .filter { group -> group.sumOf { it.third.toDouble() } / all >= 0.005 }
            .map { group -> group.maxBy { (_, c, n) -> n * c.chroma } }
            // The one that shines, however little of it there is: a lit window over a red roof.
            .maxByOrNull { (_, c, _) -> c.chroma.coerceAtMost(60.0) * c.tone }?.first
    }

    private fun colors(bitmap: Bitmap): Map<Int, Int> {
        val small = bitmap.scale(SAMPLE_PX, SAMPLE_PX)
        val pixels = IntArray(SAMPLE_PX * SAMPLE_PX)
        small.getPixels(pixels, 0, SAMPLE_PX, 0, 0, SAMPLE_PX, SAMPLE_PX)
        if (small !== bitmap) small.recycle()
        return QuantizerCelebi.quantize(pixels, 128)
    }

    private const val SAMPLE_PX = 112
    private const val NO_COLOR = 0
}
