package com.vysio.domain.usecase

import com.vysio.data.model.IndexedChunk
import com.vysio.domain.model.Hit
import com.vysio.domain.model.SearchMode
import org.junit.Assert.assertEquals
import org.junit.Test

class RankingTest {

    @Test fun queryWordsDropShortAndSmallWordsInAnyScript() {
        assertEquals(setOf("dentist", "डॉक्टर", "2026"), queryWords("When is THE dentist? डॉक्टर in 2026, ok"))
    }

    @Test fun scoreChunksCountsWordsAndTakesTheDotProduct() {
        val chunks = listOf(IndexedChunk(1, "Pay the Power bill", floatArrayOf(1f, 0f)), IndexedChunk(2, "milk", floatArrayOf(0f, 1f)))
        val hits = scoreChunks(floatArrayOf(0.6f, 0.8f), setOf("power", "bill"), chunks)
        assertEquals(listOf(Hit(1, "Pay the Power bill", 0.6f, 2), Hit(2, "milk", 0.8f, 0)), hits)
        assertEquals(0f, scoreChunks(null, emptySet(), chunks).first().cosine)
    }

    private val hits = listOf(
        Hit(1, "a", cosine = 0.9f, words = 0),
        Hit(2, "b", cosine = 0.5f, words = 1),
        Hit(3, "c", cosine = 0.7f, words = 2),
        Hit(3, "c2", cosine = 0.1f, words = 1),
    )

    @Test fun byMeaningAndByWords() {
        assertEquals(listOf(1L, 3, 2, 3), byMeaning(hits).map { it.noteId })
        assertEquals(listOf("c", "b", "c2"), byWords(hits).map { it.text }) // no words, no place
    }

    @Test fun fusionRewardsAHighPlaceOnBothLists() {
        // "c" is 2nd by meaning and 1st by words: it beats "a", which is 1st by meaning only.
        assertEquals(listOf("c", "b", "c2", "a"), fuse(hits).map { it.text })
    }

    @Test fun rankKeepsEachNotesBestPieceAndTakesK() {
        assertEquals(listOf("c", "b"), rank(hits, SearchMode.WORDS).map { it.text })
        assertEquals(listOf("a", "c", "b"), rank(hits, SearchMode.MEANING).map { it.text })
        assertEquals(listOf(3L), rank(hits, SearchMode.BOTH, k = 1).map { it.noteId })
    }
}
