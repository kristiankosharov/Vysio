package com.vysio.core.image

import android.graphics.Bitmap
import android.graphics.ImageDecoder

/**
 * Shrinks while decoding, so the full 48 MB picture never sits in memory, and applies the EXIF rotation.
 * Blocking: call it off the main thread.
 */
fun decodeScaled(source: ImageDecoder.Source, maxSide: Int): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width
        val h = info.size.height
        val scale = maxSide.toFloat() / maxOf(w, h)
        if (scale < 1f) decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
    }
