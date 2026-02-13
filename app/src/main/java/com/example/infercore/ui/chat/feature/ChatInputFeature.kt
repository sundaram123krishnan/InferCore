package com.example.infercore.ui.chat.feature

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ChatInputState(
    val inputText: String = ""
)

class ChatInputFeature {
    private val _state = MutableStateFlow(ChatInputState())
    val state: StateFlow<ChatInputState> = _state.asStateFlow()

    fun updateInputText(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    fun clearInput() {
        _state.update { it.copy(inputText = "") }
    }
}
