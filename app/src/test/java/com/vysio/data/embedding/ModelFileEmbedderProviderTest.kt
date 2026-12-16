package com.vysio.data.embedding

import android.content.Context
import com.vysio.testing.FakeEmbedder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ModelFileEmbedderProviderTest {

    @get:Rule val tmp = TemporaryFolder()

    private val created = mutableListOf<File>()
    private val fake = FakeEmbedder()
    private fun provider(dir: File?) = ModelFileEmbedderProvider(dir, tmp.root) { model, _ -> created += model; fake }

    @Test fun noModelFileMeansNoEmbedder() {
        val dir = tmp.newFolder("files")
        File(dir, "notes.txt").writeText("not a model")
        File(dir, "folder.litertlm").mkdir()
        val provider = provider(dir)
        assertNull(provider.embedderOrNull())
        assertEquals(dir.absolutePath, provider.modelFolder)
    }

    @Test fun noExternalStorageFallsBackToTheUsualFolder() {
        val provider = provider(null)
        assertNull(provider.embedderOrNull())
        assertEquals("/sdcard/Android/data/com.vysio/files", provider.modelFolder)
    }

    @Test fun anyLitertlmFileIsUsedAndTheEmbedderIsCreatedOnce() = runTest {
        val dir = tmp.newFolder("files")
        File(dir, "b.litertlm").writeText("b")
        File(dir, "a.litertlm").writeText("a")
        val provider = provider(dir)

        assertSame(fake, provider.embedderOrNull())
        assertSame(fake, provider.embedderOrNull())
        assertEquals(listOf("a.litertlm"), created.map { it.name })

        assertFalse(provider.isLoaded)
        fake.forSimilarity("hello")
        assertTrue(provider.isLoaded)
    }

    @Test fun theHiltConstructorLooksInExternalFiles() {
        val dir = tmp.newFolder("external")
        val context = mockk<Context> {
            every { getExternalFilesDir(null) } returns dir
            every { cacheDir } returns tmp.root
        }
        val provider = ModelFileEmbedderProvider(context)
        assertEquals(dir.absolutePath, provider.modelFolder)
        assertNull(provider.embedderOrNull())
        assertFalse(provider.isLoaded)
    }
}
