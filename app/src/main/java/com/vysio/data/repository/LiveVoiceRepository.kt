package com.vysio.data.repository

/** Agora's live voice: whether this build has a server address, and whether the server answers now. */
interface LiveVoiceRepository {
    val configured: Boolean
    /** False when the server or its tunnel is down. Never throws. */
    suspend fun reachable(): Boolean
}
