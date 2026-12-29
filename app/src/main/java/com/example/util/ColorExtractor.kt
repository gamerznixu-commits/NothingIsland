package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable

object ColorExtractor {

    fun drawableToBitmap(drawable: Drawable?, targetSize: Int = 96): Bitmap? {
        if (drawable == null) return null
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                return Bitmap.createScaledBitmap(drawable.bitmap, targetSize, targetSize, true)
            }
            val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    /**
     * Fast HSV-weighted dominant vibrant color extraction without external Palette dependency.
     */
    fun extractDominantColor(bitmap: Bitmap?, fallbackArgb: Long = 0xFFD71921): Long {
        if (bitmap == null || bitmap.isRecycled) return fallbackArgb
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
            val hsv = FloatArray(3)
            val buckets = IntArray(36)
            val bucketR = FloatArray(36)
            val bucketG = FloatArray(36)
            val bucketB = FloatArray(36)

            for (y in 0 until scaled.height) {
                for (x in 0 until scaled.width) {
                    val px = scaled.getPixel(x, y)
                    val a = Color.alpha(px)
                    if (a < 160) continue
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    Color.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (sat < 0.22f || value < 0.2f || value > 0.96f) continue
                    val idx = ((hsv[0] / 10f).toInt()).coerceIn(0, 35)
                    val weight = (sat * 100f).toInt().coerceAtLeast(1)
                    buckets[idx] += weight
                    bucketR[idx] += r * weight
                    bucketG[idx] += g * weight
                    bucketB[idx] += b * weight
                }
            }

            var bestIdx = -1
            var bestScore = 0
            for (i in 0 until 36) {
                if (buckets[i] > bestScore) {
                    bestScore = buckets[i]
                    bestIdx = i
                }
            }

            if (bestIdx == -1 || bestScore == 0) return fallbackArgb
            val r = (bucketR[bestIdx] / bestScore).toInt().coerceIn(0, 255)
            val g = (bucketG[bestIdx] / bestScore).toInt().coerceIn(0, 255)
            val b = (bucketB[bestIdx] / bestScore).toInt().coerceIn(0, 255)
            // Lift brightness slightly so edge light stays luminous on pure OLED black
            Color.RGBToHSV(r, g, b, hsv)
            hsv[1] = hsv[1].coerceAtLeast(0.65f)
            hsv[2] = hsv[2].coerceAtLeast(0.88f)
            Color.HSVToColor(255, hsv).toLong() and 0xFFFFFFFFL
        }.getOrDefault(fallbackArgb)
    }

    fun formatHex(argb: Long): String {
        val rgb = argb and 0xFFFFFFL
        return String.format("#%06X", rgb)
    }

    fun parseHexColor(input: String): Long? {
        val cleaned = input.trim().removePrefix("#").uppercase()
        if (cleaned.length != 6 && cleaned.length != 8) return null
        return runCatching {
            val parsed = cleaned.toLong(16)
            if (cleaned.length == 6) (0xFF000000L or parsed) else parsed
        }.getOrNull()
    }
}
