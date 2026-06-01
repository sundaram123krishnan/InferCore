package com.example.infercore.data.model.catalog

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl


internal object HuggingFaceEndpoints {

    private const val HOST = "https://huggingface.co"
    private const val API = "$HOST/api"
    private const val MODELS = "$API/models"

    private const val PARAM_FILTER = "filter"
    private const val PARAM_FULL = "full"
    private const val PARAM_LIMIT = "limit"
    private const val PARAM_SEARCH = "search"
    private const val FILTER_GGUF = "gguf"
    private const val FULL_LISTING = "true"
    private const val RESULT_LIMIT = "12"

    fun search(query: String): HttpUrl = MODELS.toHttpUrl().newBuilder()
        .addQueryParameter(PARAM_FILTER, FILTER_GGUF)
        .addQueryParameter(PARAM_FULL, FULL_LISTING)
        .addQueryParameter(PARAM_LIMIT, RESULT_LIMIT)
        .addQueryParameter(PARAM_SEARCH, query)
        .build()

    fun fileTree(repoId: String): HttpUrl = "$MODELS/$repoId/tree/main".toHttpUrl()

    fun organizationOverview(provider: String): HttpUrl =
        "$API/organizations/$provider/overview".toHttpUrl()

    fun userOverview(provider: String): HttpUrl =
        "$API/users/$provider/overview".toHttpUrl()

    fun downloadUrl(repoId: String, fileName: String): String =
        "$HOST/$repoId/resolve/main/$fileName"
}
