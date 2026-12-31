package com.gregmking.modemade.podcasts

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import com.gregmking.modemade.podcasts.BuildConfig
import java.io.File
import org.junit.Assert.assertTrue

/**
 * Saves a picture of this for review, as build/podcast-renders/<skin>/[name].png. Covers load and fade in on the real clock, which the test's
 * own doesn't wait for, so it's taken once it has looked the same [still] times in a row.
 */
internal fun SemanticsNodeInteraction.savePicture(name: String, still: Int = 2) {
    var picture = captureToImage().asAndroidBitmap()
    var same = 1
    repeat(50) {
        if (same >= still) return@repeat
        Thread.sleep(200)
        val next = captureToImage().asAndroidBitmap()
        same = if (next.sameAs(picture)) same + 1 else 1
        picture = next
    }
    val output = File("build/podcast-renders/${BuildConfig.FLAVOR}", "$name.png")
    output.parentFile!!.mkdirs()
    output.outputStream().use { assertTrue(picture.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    assertTrue("$name never stood still", same >= still)
}
