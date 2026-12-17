package com.vysio.data.index

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Room can't store a FloatArray, so a vector is kept as 4 bytes per number: 3 KB for 768 numbers. */
fun FloatArray.toBytes(): ByteArray =
    ByteBuffer.allocate(size * 4).order(ByteOrder.LITTLE_ENDIAN)
        .also { it.asFloatBuffer().put(this) }.array()

fun ByteArray.toFloats(): FloatArray =
    FloatArray(size / 4).also {
        ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it)
    }
