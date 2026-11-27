package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.model.AutomationRule
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.Household
import com.example.data.model.SmartDevice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val executedActions: List<String> = emptyList(),
    val failed: Boolean = false
)

sealed interface AiInputState {
    data object Idle : AiInputState
    data object Thinking : AiInputState
    data class Streaming(val partialText: String) : AiInputState
    data class Error(val message: String) : AiInputState
}

class AiAssistantViewModel(
    private val assistant: SmartHomeAiAssistant
) : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome",
                fromUser = false,
                text = "Hi! I'm Eclipse AI. Ask me how to link Bluetooth devices or use offline SOS, or tell me to control your linked appliances, routines, and automation rules."
            )
        )
    )
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _inputState = MutableStateFlow<AiInputState>(AiInputState.Idle)
    val inputState: StateFlow<AiInputState> = _inputState.asStateFlow()

    fun sendMessage(
        prompt: String,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _inputState.value is AiInputState.Thinking || _inputState.value is AiInputState.Streaming) return

        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean
        )
        _messages.value = _messages.value + userMsg
        _inputState.value = AiInputState.Thinking

        viewModelScope.launch {
            try {
                val result = assistant.sendUserMessage(
                    userMessage = clean,
                    household = household,
                    devices = devices,
                    sensors = sensors,
                    routines = routines,
                    rules = rules,
                    onStreamingText = { partial ->
                        if (partial.isNotBlank()) {
                            _inputState.value = AiInputState.Streaming(partial)
                        }
                    }
                )
                val botMsg = AiChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = result.replyText,
                    executedActions = result.executedActions
                )
                _messages.value = _messages.value + botMsg
                _inputState.value = AiInputState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                val errText = "Request timed out after 60 seconds. Please try again."
                _messages.value = _messages.value + AiChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = errText,
                    failed = true
                )
                _inputState.value = AiInputState.Error(errText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                val errText = e.localizedMessage ?: "AI Assistant request failed."
                _messages.value = _messages.value + AiChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = errText,
                    failed = true
                )
                _inputState.value = AiInputState.Error(errText)
            }
        }
    }

    fun clearError() {
        if (_inputState.value is AiInputState.Error) {
            _inputState.value = AiInputState.Idle
        }
    }

    private companion object {
        const val TAG = "AiAssistantVM"
    }
}
