package com.example.infercore.data.model

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.data.util.toStringList
import com.example.infercore.domain.model.DataError
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.ModelCatalog
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelQuery
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.withContext
import org.json.JSONArray

class HuggingFaceCatalog(
    private val accessToken: String?,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger
) : ModelCatalog {
    override suspend fun searchModels(query: ModelQuery): DataResult<List<ModelInfo>> {
        return withContext(dispatchers.io) {
            var connection: HttpURLConnection? = null
            try {
                val encodedQuery = URLEncoder.encode(query.searchText, "UTF-8")
                val url = URL("https://huggingface.co/api/models?search=$encodedQuery")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    requestMethod = "GET"
                    accessToken?.let { token ->
                        setRequestProperty("Authorization", "Bearer $token")
                    }
                }

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    return@withContext DataResult.Failure(
                        DataError.Unauthorized("Hugging Face token is invalid.")
                    )
                }
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext DataResult.Failure(
                        DataError.NetworkFailure("Hugging Face request failed: $responseCode")
                    )
                }

                val responseBody = connection.inputStream.bufferedReader().use { it.readText() }
                val models = parseModels(responseBody, query)
                DataResult.Success(models)
            } catch (throwable: Throwable) {
                logger.e("Failed to fetch Hugging Face models", throwable)
                DataResult.Failure(DataError.Unknown(throwable.message ?: "Unknown error"))
            } finally {
                connection?.disconnect()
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
