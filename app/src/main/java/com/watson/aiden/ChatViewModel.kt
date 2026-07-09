package com.watson.aiden

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watson.aiden.data.model.DeviceInfoRequest
import com.watson.aiden.data.model.NextStepRequest
import com.watson.aiden.data.model.StartConversationRequest
import com.watson.aiden.data.model.Step
import com.watson.aiden.data.remote.NetworkModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val currentStep: Step? = null,
    val conversationId: String? = null,
    val sessionId: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val api = NetworkModule.conversationApi

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    init {
        startConversation()
    }

    fun startConversation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val context = getApplication<Application>()
                val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                val appVersion = packageInfo.versionName ?: "1.0"

                val deviceInfo = DeviceInfoRequest(
                    platform = "android",
                    locale = Locale.getDefault().toLanguageTag(),
                    appVersion = appVersion
                )
                val response = api.startConversation(
                    StartConversationRequest(deviceInfo = deviceInfo)
                )
                val step = response.step
                _uiState.update {
                    it.copy(
                        conversationId = response.id,
                        sessionId = response.sessionId ?: response.id,
                        currentStep = step,
                        isLoading = false,
                        messages = buildBotMessages(step)
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = e.message ?: "Failed to start conversation")
                }
            }
        }
    }

    fun sendAnswer(stepId: String, answer: String, displayText: String = answer) {
        val sessionId = _uiState.value.sessionId ?: run {
            _uiState.update { it.copy(error = "No active session. Please restart.") }
            return
        }

        // Append user message immediately before the network call
        _uiState.update {
            it.copy(
                messages = it.messages + ChatMessage(displayText, isBot = false),
                isLoading = true,
                error = null
            )
        }

        viewModelScope.launch {
            try {
                val response = api.nextStep(
                    NextStepRequest(
                        sessionId = sessionId,
                        stepId = stepId,
                        value = answer
                    )
                )
                val step = response.step
                _uiState.update {
                    it.copy(
                        currentStep = step,
                        sessionId = response.sessionId ?: it.sessionId,
                        isLoading = false,
                        messages = it.messages + buildBotMessages(step)
                    )
                }
            } catch (e: Exception) {
                // Roll back user message on failure so user can retry
                _uiState.update {
                    it.copy(
                        messages = it.messages.dropLast(1),
                        isLoading = false,
                        error = e.message ?: "Something went wrong"
                    )
                }
            }
        }
    }

    fun abandonConversation() {
        val sessionId = _uiState.value.sessionId ?: return
        viewModelScope.launch {
            try {
                val response = api.nextStep(
                    NextStepRequest(sessionId = sessionId, stepId = "abandon", value = "")
                )
                val step = response.step
                _uiState.update {
                    it.copy(
                        currentStep = step,
                        isLoading = false,
                        messages = it.messages + buildBotMessages(step)
                    )
                }
            } catch (_: Exception) { /* silent — UI handles it locally */ }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun buildBotMessages(step: Step?): List<ChatMessage> {
        if (step == null) return emptyList()
        val msgs = mutableListOf<ChatMessage>()
        step.message?.takeIf { it.isNotBlank() }?.let { msgs += ChatMessage(it, isBot = true) }
        step.question?.takeIf { it.isNotBlank() }?.let { msgs += ChatMessage(it, isBot = true) }
        return msgs
    }
}
