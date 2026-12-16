package com.vysio.data.model

/** What an embedding request gives back: a value, no model on the phone, or an error. */
sealed interface EmbeddingOutcome<out T> {
    data class Done<T>(val value: T) : EmbeddingOutcome<T>
    data class ModelMissing(val folder: String) : EmbeddingOutcome<Nothing>
    data class Failed(val message: String) : EmbeddingOutcome<Nothing>
}

/** Transforms a [EmbeddingOutcome.Done] value; a missing model or a failure passes through. */
inline fun <T, R> EmbeddingOutcome<T>.map(transform: (T) -> R): EmbeddingOutcome<R> = when (this) {
    is EmbeddingOutcome.Done -> EmbeddingOutcome.Done(transform(value))
    is EmbeddingOutcome.ModelMissing -> this
    is EmbeddingOutcome.Failed -> this
}
