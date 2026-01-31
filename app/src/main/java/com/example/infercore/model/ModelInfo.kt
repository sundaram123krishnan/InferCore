package com.example.infercore.model

data class ModelInfo(
    val id: String,
    val displayName: String,
    val tags: List<String> = emptyList(),
    val sizeBytes: Long? = null
)
