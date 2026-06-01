package com.example.infercore.domain.model

sealed interface ModelSource {
    val id: String

    sealed interface Url : ModelSource {
        val url: String
        val fileName: String

        data class HuggingFace(val info: ModelInfo) : Url {
            init {
                require(!info.downloadUrl.isNullOrBlank()) {
                    "HuggingFace source requires info.downloadUrl"
                }
            }

            override val id: String get() = info.id
            override val url: String get() = info.downloadUrl!!
            override val fileName: String get() = info.fileName
        }

        data class External(override val url: String) : Url {
            override val id: String get() = "url:$url"
            override val fileName: String get() {
                val raw = url.substringBefore('?').substringAfterLast('/').ifBlank { "model.gguf" }
                return if (raw.endsWith(".gguf", ignoreCase = true)) raw else "$raw.gguf"
            }
        }
    }

    data class LocalFile(val uriString: String, val fileName: String? = null,) : ModelSource {
        override val id: String get() = "local:$uriString"
    }
}

val ModelSource.displayFileName: String
    get() = when (this) {
        is ModelSource.Url -> fileName
        is ModelSource.LocalFile -> fileName ?: uriString.substringAfterLast('/')
    }
