package com.vysio.data.model

/** Where to download a model from, and what the finished file must be. */
data class ModelSpec(
    val name: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val fileName: String,
) {
    val sizeMb: Long get() = sizeBytes / 1_000_000

    /** The unique WorkManager name, so the model has at most one download. */
    val workName: String get() = "model-download-$fileName"
}

private const val MODEL_HOST = "https://pub-9115faaabd264d44be860afcd1854df1.r2.dev"

/**
 * The meaning model: EmbeddingGemma 2, text only, for any phone's CPU (Apache-2.0, from litert-community).
 * Kept in the Cloudflare R2 bucket, which supports Range, so downloads resume.
 */
val EMBEDDING_MODEL = ModelSpec(
    name = "EmbeddingGemma 2 (270M)",
    url = "$MODEL_HOST/embeddinggemma-2-text-270m.litertlm",
    sha256 = "2d079ee2f6f066b1f368e8d7c819f55214eaef1d0513b312321901f30ab286fb",
    sizeBytes = 164_626_432L,
    fileName = "embeddinggemma-2-text-270m.litertlm",
)

/** What the model card shows. */
sealed interface ModelState {
    data object NotDownloaded : ModelState
    /** Enqueued: waiting for the network or for the next retry. */
    data object Waiting : ModelState
    data class Downloading(val doneMb: Long, val totalMb: Long) : ModelState
    /** Downloaded; hashing the file. */
    data object Checking : ModelState
    data object Ready : ModelState
    data class Failed(val reason: String) : ModelState
}
