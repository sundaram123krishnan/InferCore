package com.example.infercore.model

import com.example.infercore.core.DefaultDispatcherProvider
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.AndroidLogger
import com.example.infercore.core.logging.Logger
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class HuggingFaceCatalog(
    private val accessToken: String? = null,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    private val logger: Logger = AndroidLogger("HuggingFaceCatalog")
) : ModelCatalog {
    override suspend fun searchModels(query: ModelQuery): ModelResult<List<ModelInfo>> {
        return withContext(dispatchers.io) {
            try {
                val encodedQuery = URLEncoder.encode(query.searchText, "UTF-8")
                val url = URL("https://huggingface.co/api/models?search=$encodedQuery")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    requestMethod = "GET"
                    accessToken?.let { token ->
                        setRequestProperty("Authorization", "Bearer $token")
                    }
                }

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    return@withContext ModelResult.Failure(
                        ModelError.Unauthorized("Hugging Face token is invalid.")
                    )
                }
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext ModelResult.Failure(
                        ModelError.NetworkFailure("Hugging Face request failed: $responseCode")
                    )
                }

                val responseBody = connection.inputStream.bufferedReader().use { it.readText() }
                val models = parseModels(responseBody, query)
                ModelResult.Success(models)
            } catch (throwable: Throwable) {
                logger.e("Failed to fetch Hugging Face models", throwable)
                ModelResult.Failure(ModelError.Unknown(throwable.message ?: "Unknown error"))
            }
        }
    }

    private fun parseModels(json: String, query: ModelQuery): List<ModelInfo> {
        val array = JSONArray(json)
        val results = mutableListOf<ModelInfo>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id")
            if (id.isBlank()) continue

            val tags = item.optJSONArray("tags")?.toStringList().orEmpty()
            if (query.tags.isNotEmpty() && query.tags.none { tags.contains(it) }) {
                continue
            }

            val sizeBytes = item.optLong("size", -1L).takeIf { it > 0 }
            results.add(
                ModelInfo(
                    id = id,
                    displayName = id,
                    tags = tags,
                    sizeBytes = sizeBytes
                )
            )
        }
        return results
    }
}

private fun JSONArray.toStringList(): List<String> {
    val list = mutableListOf<String>()
    for (index in 0 until length()) {
        list.add(optString(index))
    }
    return list
}
