package com.vysio.data.download

import com.vysio.data.model.EMBEDDING_MODEL
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Sha256Test {

    private fun tempFile(bytes: ByteArray) = File.createTempFile("sha", ".bin").apply {
        deleteOnExit()
        writeBytes(bytes)
    }

    @Test fun hashesLikeShasum() = runTest {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256(tempFile("abc".toByteArray())))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256(tempFile(ByteArray(0))))
    }

    @Test fun hashesFilesBiggerThanItsBuffer() = runTest {
        val bytes = ByteArray(2_500_000) { (it % 251).toByte() }
        val whole = sha256(tempFile(bytes))
        bytes[2_400_000] = 0x7f
        assertNotEquals(whole, sha256(tempFile(bytes))) // one byte past the first buffers changes it
    }

    @Test fun theModelIsALitertlmFileWithAFullHash() {
        assertTrue(Regex("[0-9a-f]{64}").matches(EMBEDDING_MODEL.sha256))
        assertTrue(EMBEDDING_MODEL.fileName.endsWith(".litertlm")) // the embedder only loads .litertlm files
        assertEquals("model-download-embeddinggemma-2-text-270m.litertlm", EMBEDDING_MODEL.workName)
        assertEquals(164, EMBEDDING_MODEL.sizeMb)
    }
}
