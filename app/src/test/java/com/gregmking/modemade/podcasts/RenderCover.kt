package com.gregmking.modemade.podcasts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import java.io.File

/**
 * Original geometric warm cover for host test captures only. A local file and real app image
 * pipeline prove artwork pixels are decoded; no third-party art or audio is bundled.
 */
internal fun renderCover(file: File): String {
    val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, 256f, Color.rgb(255, 185, 92), Color.rgb(188, 74, 45), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, 256f, 256f, paint)
    paint.shader = null
    paint.color = Color.rgb(255, 239, 182)
    canvas.drawCircle(128f, 128f, 61f, paint)
    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    bitmap.recycle()
    return Uri.fromFile(file).toString()
}

/** Look for a meaningful area of both warm gradient and pale circle within the cover region. */
internal fun Bitmap.containsRenderCover(left: Float, top: Float, right: Float, bottom: Float): Boolean {
    var warm = 0
    var pale = 0
    for (i in 0..16) for (j in 0..16) {
        val x = ((left + (right - left) * i / 16) * (width - 1)).toInt().coerceIn(0, width - 1)
        val y = ((top + (bottom - top) * j / 16) * (height - 1)).toInt().coerceIn(0, height - 1)
        val color = getPixel(x, y)
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        if (r >= 195 && g in 85..200 && b < 135 && r - g >= 35 && g - b >= 20) warm++
        if (r >= 245 && g >= 220 && b in 145..214) pale++
    }
    return warm >= 10 && pale >= 3
}
