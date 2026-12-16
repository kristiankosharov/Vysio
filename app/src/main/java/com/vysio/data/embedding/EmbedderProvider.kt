package com.vysio.data.embedding

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Hands out the app's one [Embedder], or null while no model file is on the phone. */
interface EmbedderProvider {
    /** Where the model file goes: shown in the adb command when it is missing. */
    val modelFolder: String

    /** True once the model is loaded, so the next request is fast. */
    val isLoaded: Boolean

    fun embedderOrNull(): Embedder?
}

/**
 * Looks for a `.litertlm` file in getExternalFilesDir(null) (any name, so a newer model just works)
 * and creates the Embedder once, the first time one is asked for.
 */
@Singleton
class ModelFileEmbedderProvider internal constructor(
    private val modelDir: File?,
    private val cacheDir: File,
    private val create: (model: File, cacheDir: File) -> Embedder,
) : EmbedderProvider {

    @Inject constructor(@ApplicationContext context: Context) :
        this(context.getExternalFilesDir(null), context.cacheDir, ::LiteRtEmbedder)

    override val modelFolder: String = modelDir?.absolutePath ?: "/sdcard/Android/data/com.vysio/files"

    private var embedder: Embedder? = null

    override val isLoaded: Boolean get() = embedder?.isReady == true

    @Synchronized
    override fun embedderOrNull(): Embedder? {
        embedder?.let { return it }
        val model = modelDir
            ?.listFiles { file -> file.isFile && file.extension == MODEL_EXTENSION }
            ?.minByOrNull { it.name }
            ?: return null
        return create(model, cacheDir).also { embedder = it }
    }

    companion object {
        const val MODEL_EXTENSION = "litertlm"
    }
}
