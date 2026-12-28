package com.vysio.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThumbnailCacheTest {
    @Test fun dropsTheLeastRecentlyShownWhenFull() {
        val cache = ThumbnailCache<String>(maxBytes = 10) { it.length }
        cache["a"] = "aaaa"
        cache["b"] = "bbbb"
        assertEquals("aaaa", cache["a"]) // shown again: b is now the oldest
        cache["c"] = "cccc"
        assertNull(cache["b"])
        assertEquals("aaaa", cache["a"])
        assertEquals("cccc", cache["c"])
    }
}
