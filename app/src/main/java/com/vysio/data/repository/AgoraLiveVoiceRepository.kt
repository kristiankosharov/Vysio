package com.vysio.data.repository

import com.androidengineers.agent_quickstart_android.config.QuickstartConfig
import com.androidengineers.agent_quickstart_android.data.ConversationRepository
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/** Asks the voice server's /health, and gives up quickly: the microphone falls back to Google speech instead. */
class AgoraLiveVoiceRepository @Inject constructor() : LiveVoiceRepository {
    private val server by lazy { ConversationRepository() }

    override val configured: Boolean get() = QuickstartConfig.isConfigured

    override suspend fun reachable(): Boolean {
        if (!configured) return false
        return try {
            val status = withTimeoutOrNull(HEALTH_TIMEOUT_MS.milliseconds) { server.checkHealth().status }
            if (status != "ok") Log.w(TAG, "Voice server not ready: ${status ?: "no answer in $HEALTH_TIMEOUT_MS ms"}")
            status == "ok"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Voice server unreachable", e)
            false
        }
    }

    private companion object {
        const val HEALTH_TIMEOUT_MS = 8_000L // the first call through a tunnel can take several seconds
        const val TAG = "LiveVoice"
    }
}
