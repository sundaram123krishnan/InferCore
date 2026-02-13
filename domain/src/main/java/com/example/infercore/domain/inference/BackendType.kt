package com.example.infercore.domain.inference

enum class BackendType(val id: Int, val displayName: String) {
    LLAMA(0, "Llama.cpp"),
    SD(1, "Stable Diffusion");

    companion object {
        fun fromId(id: Int): BackendType? = entries.find { it.id == id }
    }
}
