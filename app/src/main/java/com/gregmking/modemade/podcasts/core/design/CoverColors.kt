package com.gregmking.modemade.podcasts.core.design

import android.graphics.Bitmap
import androidx.core.graphics.scale
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score

/** Cover colors: one seed color per artwork, picked the way Android picks wallpaper colors (Celebi quantizer + Score). */
object CoverColors {
    /** The cover's seed color, or null for covers with no usable color (grey, black, white). */
    fun seed(bitmap: Bitmap): Int? = Score.score(colors(bitmap), 1, NO_COLOR, true).first().takeIf { it != NO_COLOR }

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
