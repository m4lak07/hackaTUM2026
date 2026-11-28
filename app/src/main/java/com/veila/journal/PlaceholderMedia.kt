package com.veila.journal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.ByteArrayOutputStream

/**
 * A generated placeholder image: flat colour plus a caption, nothing else. Simulated capture
 * (photo, imported screenshot) never ships or stores a real-looking image, so a sample can
 * never be mistaken for a real injury photo or an actual message.
 */
object PlaceholderMedia {
    fun png(caption: String, width: Int = 480, height: Int = 360): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(0xED, 0xE4, 0xF7)) // Lavender, matches the app palette
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x3E, 0x2A, 0x5C) // PlumDark
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(caption, width / 2f, height / 2f, paint)
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    }
}
