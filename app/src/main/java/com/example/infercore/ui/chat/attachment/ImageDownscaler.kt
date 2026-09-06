package com.example.infercore.ui.chat.attachment

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream

object ImageDownscaler {
    // 16 * 28, a clean multiple of Qwen-VL's patch size - keeps image tokens around ~256
    // instead of ~1000+ at the old 1024px cap
    private const val MAX_DIMENSION = 448
    private const val JPEG_QUALITY = 85

    fun downscale(context: Context, uri: String, maxDimension: Int = MAX_DIMENSION): ByteArray? {
        val parsed = uri.toUri()
        val resolver = context.contentResolver

        // decodeStream() returns null in bounds-only mode, so check the stream separately
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(parsed) ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        val decoded = resolver.openInputStream(parsed)
            ?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
            ?: return null

        val scaled = capToMaxDimension(decoded, maxDimension)
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        return output.toByteArray()
    }

    private fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= maxDimension && h / 2 >= maxDimension) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    private fun capToMaxDimension(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largestSide = maxOf(bitmap.width, bitmap.height)
        if (largestSide <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / largestSide
        val targetWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
