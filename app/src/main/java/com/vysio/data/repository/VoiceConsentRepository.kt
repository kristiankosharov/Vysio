package com.vysio.data.repository

/** The answer to "your voice goes to Agora": null until the user has chosen. */
interface VoiceConsentRepository {
    fun answer(): Boolean?
    fun save(answer: Boolean?)
}
