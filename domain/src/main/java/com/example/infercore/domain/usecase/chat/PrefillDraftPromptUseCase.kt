package com.example.infercore.domain.usecase.chat

import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceResult

class PrefillDraftPromptUseCase(private val gateway: InferenceGateway) {
    suspend operator fun invoke(prompt: String): InferenceResult<Unit> {
        return gateway.prefillDraft(prompt)
    }
}
