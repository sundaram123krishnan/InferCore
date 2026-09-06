package com.example.infercore.ui.chat.attachment

import com.example.infercore.domain.model.InstalledModel

enum class AttachmentKind { IMAGE, DOCUMENT }

/**
 * What the chat input's attach button offers right now. Derived from the loaded
 * models — images need a vision chat model, documents need the embedding model —
 * so the input bar pattern-matches on this instead of reading loose booleans.
 */
sealed interface AttachmentAffordance {

    data object None : AttachmentAffordance

    data class Single(val kind: AttachmentKind) : AttachmentAffordance

    data object ImageOrDocument : AttachmentAffordance

    companion object {
        fun from(chatModel: InstalledModel.Chat?, embeddingModelReady: Boolean): AttachmentAffordance {
            val image = chatModel?.vision == true
            return when {
                image && embeddingModelReady -> ImageOrDocument
                image -> Single(AttachmentKind.IMAGE)
                embeddingModelReady -> Single(AttachmentKind.DOCUMENT)
                else -> None
            }
        }
    }
}
