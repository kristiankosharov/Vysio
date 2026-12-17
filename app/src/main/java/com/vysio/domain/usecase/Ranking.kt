package com.vysio.domain.usecase

import com.vysio.data.embedding.dot
import com.vysio.data.model.IndexedChunk
import com.vysio.domain.model.Hit
import com.vysio.domain.model.SearchMode

/** Words in almost every question. They say nothing about which note fits. */
private val smallWords = ("the and for are was what when where which who how does did can you your " +
    "have has this that with from about there").split(" ").toSet()

/** The words worth matching: letters and digits in any script, longer than 2, not small words. */
fun queryWords(query: String): Set<String> =
    query.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.length > 2 && it !in smallWords }.toSet()

/** One pass scores every piece both ways. With no query vector (Words mode) the meaning score is 0. */
fun scoreChunks(queryVector: FloatArray?, words: Set<String>, chunks: List<IndexedChunk>): List<Hit> =
    chunks.map { c ->
        val text = c.text.lowercase()
        Hit(c.noteId, c.text, queryVector?.let { dot(it, c.vector) } ?: 0f, words.count { it in text })
    }

fun byMeaning(hits: List<Hit>): List<Hit> = hits.sortedByDescending { it.cosine }

fun byWords(hits: List<Hit>): List<Hit> = hits.filter { it.words > 0 }.sortedByDescending { it.words }

/**
 * Reciprocal rank fusion. A cosine and a word count are on different scales, so only the places
 * count: place p earns 1 / (60 + p). A high place on either list counts, on both lists counts more;
 * the 60 stops first place from winning everything.
 */
fun fuse(hits: List<Hit>, depth: Int = 20): List<Hit> {
    val points = HashMap<Hit, Double>()
    for (list in listOf(byMeaning(hits).take(depth), byWords(hits).take(depth))) {
        list.forEachIndexed { place, hit -> points.merge(hit, 1.0 / (60 + place + 1), Double::plus) }
    }
    return points.entries.sortedByDescending { it.value }.map { it.key }
}

/** The top [k] notes, each shown by its best piece only. */
fun rank(hits: List<Hit>, mode: SearchMode, k: Int = 5): List<Hit> =
    when (mode) {
        SearchMode.WORDS -> byWords(hits)
        SearchMode.MEANING -> byMeaning(hits)
        SearchMode.BOTH -> fuse(hits)
    }.distinctBy { it.noteId }.take(k)
