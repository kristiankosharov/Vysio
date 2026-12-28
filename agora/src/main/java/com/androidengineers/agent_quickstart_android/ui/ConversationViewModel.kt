package com.androidengineers.agent_quickstart_android.ui

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.androidengineers.agent_quickstart_android.config.QuickstartConfig
import com.androidengineers.agent_quickstart_android.data.ConversationRepository
import com.androidengineers.agent_quickstart_android.model.ConversationUiState
import com.androidengineers.agent_quickstart_android.rtc.AgoraConversationSessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ConversationViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = ConversationRepository()
    private val sessionManager = AgoraConversationSessionManager(application)
    private val _uiState = MutableStateFlow(ConversationUiStateMapper.freshUiState())

    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()

    private var activeAgentId: String? = null
    private var startJob: Job? = null

    /** Tells the server an agent is no longer needed. Outlives this ViewModel, so closing the app doesn't cancel it. */
    private val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var themeInitialized: Boolean = false

    init {
        viewModelScope.launch {
            sessionManager.snapshot.collectLatest { snapshot ->
                _uiState.update { current ->
                    ConversationUiStateMapper.mergeSession(current, snapshot)
                }
            }
        }
    }

    fun updateMicrophonePermission(granted: Boolean) {
        _uiState.update { it.copy(microphonePermissionGranted = granted) }
    }

    fun initializeTheme(systemDarkTheme: Boolean) {
        if (themeInitialized) {
            return
        }
        themeInitialized = true
        _uiState.update { it.copy(isDarkTheme = systemDarkTheme) }
    }

    fun toggleTheme() {
        themeInitialized = true
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun startConversation() {
        val currentState = _uiState.value
        if (currentState.isStarting || currentState.isStopping) {
            return
        }
        if (!QuickstartConfig.isConfigured) {
            _uiState.update {
                it.copy(
                    errorMessage = QuickstartConfig.startupHelpMessage(),
                    warningMessage = null,
                )
            }
            return
        }
        if (!currentState.microphonePermissionGranted) {
            _uiState.update {
                it.copy(
                    errorMessage = "Microphone access is required to publish your voice to the Agora channel.",
                    warningMessage = null,
                )
            }
            return
        }
        val previous = startJob // cancelled by an End: let it clean up before the engine is used again
        startJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isStarting = true,
                    errorMessage = null,
                    warningMessage = null,
                )
            }

            previous?.join()

            runCatching {
                val healthStartedAt = SystemClock.elapsedRealtime()
                val health = repository.checkHealth()
                _uiState.update {
                    it.copy(
                        backendLatencyMs = SystemClock.elapsedRealtime() - healthStartedAt,
                        lastServerResponse = "${health.status} (${health.version})",
                    )
                }
                val bootstrap = repository.requestSessionBootstrap()
                sessionManager.connect(bootstrap) { channel, rtcUid, rtmUserId ->
                    repository.renewTokens(
                        channel = channel,
                        rtcUid = rtcUid,
                        rtmUserId = rtmUserId,
                    )
                }

                val requesterRtcUid = sessionManager.snapshot.value.localRtcUid
                    .takeIf { it > 0 }
                    ?.toString()
                    ?: bootstrap.uid
                val invite = serverScope.async {
                    runCatching {
                        repository.inviteAgent(
                            channelName = bootstrap.channel,
                            requesterRtcUid = requesterRtcUid,
                        )
                    }
                }
                val inviteAttempt = try {
                    invite.await()
                } catch (e: CancellationException) {
                    // Ended while the agent was being invited: once it's there, send it away again.
                    serverScope.launch { invite.await().getOrNull()?.let { leave(it.agentId, bootstrap.channel) } }
                    throw e
                }
                val inviteResult = inviteAttempt.getOrNull()
                activeAgentId = inviteResult?.agentId
                sessionManager.setActiveAgentId(activeAgentId)

                val warning = inviteAttempt.exceptionOrNull()?.message?.let { message ->
                    "The Android client joined the channel, but the server could not start the Agora agent: $message"
                } ?: if (inviteResult?.agentId == null) {
                    "The Android client joined the channel, but the server returned no Agora agent ID."
                } else null

                _uiState.update { current ->
                    ConversationUiStateMapper.mergeSession(
                        current.copy(
                            isStarting = false,
                            inConversation = true,
                            canSendText = activeAgentId != null,
                            warningMessage = warning,
                        ),
                        sessionManager.snapshot.value,
                    )
                }
            }.onFailure { error ->
                // Ended by the user: endConversation did the rest. A timeout is also a CancellationException, but is an error to show.
                ensureActive()
                sessionManager.disconnect(resetSnapshot = true)
                activeAgentId = null
                _uiState.value = ConversationUiStateMapper.freshUiState(
                    permissionGranted = _uiState.value.microphonePermissionGranted,
                    errorMessage = error.message ?: "Unable to start the conversation through the quickstart server.",
                    isDarkTheme = _uiState.value.isDarkTheme,
                ).copy(lastServerResponse = "Request failed")
            }
        }
    }

    /**
     * Ends the session here first, so the microphone is off the moment you ask, also while it's still connecting.
     * Only then is the server told: that can take as long as the network does.
     */
    fun endConversation() {
        startJob?.cancel()
        val agentId = activeAgentId
        val channelName = sessionManager.snapshot.value.channelName
        activeAgentId = null
        sessionManager.disconnect(resetSnapshot = true)
        _uiState.value = ConversationUiStateMapper.freshUiState(
            permissionGranted = _uiState.value.microphonePermissionGranted,
            isDarkTheme = _uiState.value.isDarkTheme,
        )
        if (agentId != null && channelName != null) serverScope.launch { leave(agentId, channelName) }
    }

    /** If this fails, the agent leaves by itself: the server gives it a 30-second idle timeout. */
    private suspend fun leave(agentId: String, channelName: String) {
        runCatching { repository.stopConversation(agentId, channelName) }
            .onFailure { Log.w("AgoraConversation", "Leave request failed: ${it.javaClass.simpleName}") }
    }

    fun toggleMicrophone() {
        sessionManager.setMicrophoneEnabled(!_uiState.value.micRequestedEnabled)
    }

    fun updateTextDraft(text: String) {
        _uiState.update { it.copy(textDraft = text.take(2000), textActionStatus = null) }
    }

    fun sendText(speak: Boolean, append: Boolean) {
        val state = _uiState.value
        val agentId = activeAgentId ?: return
        val channel = sessionManager.snapshot.value.channelName ?: return
        val text = state.textDraft.trim()
        if (text.isEmpty() || state.isSendingText || state.isStopping || !state.inConversation) return
        _uiState.update { it.copy(isSendingText = true, textActionStatus = null) }
        viewModelScope.launch {
            val result = runCatching { repository.sendText(agentId, channel, text, speak, append) }
            // A reply from an ended session must not modify a newly started one.
            if (activeAgentId != agentId) return@launch
            _uiState.update {
                it.copy(
                    isSendingText = false,
                    textDraft = if (result.isSuccess && it.textDraft == state.textDraft) "" else it.textDraft,
                    textActionStatus = if (result.isSuccess) {
                        if (speak) "Speech request accepted" else "Instruction accepted"
                    } else null,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun clearTransientMessages() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                warningMessage = null,
            )
        }
    }

    override fun onCleared() {
        endConversation()
        sessionManager.release()
        super.onCleared()
    }
}
