package com.vysio.data.embedding

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VectorMathTest {

    @Test fun dotMultipliesAndAdds() {
        assertEquals(11f, dot(floatArrayOf(1f, 2f), floatArrayOf(3f, 4f)), 1e-6f)
    }

    @Test fun dotRefusesVectorsFromDifferentModels() {
        val e = assertThrows(IllegalArgumentException::class.java) { dot(FloatArray(3), FloatArray(4)) }
        assertEquals("Vectors from different models: 3 and 4", e.message)
    }

    @Test fun normalizeScalesToLengthOne() {
        assertArrayEquals(floatArrayOf(0.6f, 0.8f), normalize(floatArrayOf(3f, 4f)), 1e-6f)
    }

    @Test fun normalizeLeavesTheZeroVectorAlone() {
        val zero = FloatArray(3)
        assertArrayEquals(zero, normalize(zero), 0f)
    }

    @Test fun cosineIgnoresLength() {
        assertEquals(1f, cosine(floatArrayOf(1f, 2f), floatArrayOf(10f, 20f)), 1e-6f)
        assertEquals(0f, cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 5f)), 1e-6f)
        assertEquals(-1f, cosine(floatArrayOf(1f, 1f), floatArrayOf(-2f, -2f)), 1e-6f)
    }
}
