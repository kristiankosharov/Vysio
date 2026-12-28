package com.vysio.ui.components

import androidx.collection.LruCache

/**
 * Decoded thumbnails by file path, the least recently shown dropped first, at most [maxBytes] in all. A saved photo's
 * file never changes, so an entry is never stale. Only small pictures go in: a full-size one would push out the rest.
 */
class ThumbnailCache<T : Any>(maxBytes: Int, private val bytes: (T) -> Int) {
    private val pictures = object : LruCache<String, T>(maxBytes) {
        override fun sizeOf(key: String, value: T) = bytes(value)
    }

    operator fun get(path: String): T? = pictures[path]

    operator fun set(path: String, picture: T) { pictures.put(path, picture) }
}
