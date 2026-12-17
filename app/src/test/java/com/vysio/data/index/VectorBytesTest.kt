package com.vysio.data.index

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class VectorBytesTest {
    @Test fun fourBytesPerNumberAndBackAgain() {
        val vector = floatArrayOf(0.5f, -1.25f, 3e-7f, 0f)
        val bytes = vector.toBytes()
        assertEquals(16, bytes.size)
        assertArrayEquals(vector, bytes.toFloats(), 0f)
    }

    @Test fun littleEndian() {
        assertArrayEquals(byteArrayOf(0, 0, -128, 63), floatArrayOf(1f).toBytes()) // 0x3F800000
    }
}
