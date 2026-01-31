package com.example.infercore.model

data class ModelQuery(
    val searchText: String,
    val tags: List<String> = emptyList()
)
