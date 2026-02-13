package com.example.infercore.domain.model

data class ModelQuery(
    val searchText: String,
    val tags: List<String> = emptyList()
)
