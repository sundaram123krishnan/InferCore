package com.example.infercore.data.model.catalog

import com.example.infercore.domain.model.ModelCatalogApi
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSourceType
import com.example.infercore.domain.util.parseQuantization
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class HuggingFaceApi @Inject constructor(private val http: JsonHttpClient) :
    ModelCatalogApi {

    private val sizeCache = AsyncCache<String, Map<String, Long>>()

    private val avatarCache = AsyncCache<String, String>()

    override val sourceType: ModelSourceType = ModelSourceType.HUGGINGFACE

    override fun search(query: String): Flow<List<ModelInfo>> = channelFlow {
        if (query.isBlank()) return@channelFlow

        val repos = withContext(Dispatchers.IO) { fetchRepos(query) }
        if (repos.isEmpty()) {
            send(emptyList())
            return@channelFlow
        }

        send(repos.flatMap(::toModelInfoList))

        val providers =
            repos.mapTo(HashSet()) { it.id.substringBefore('/') }.filter { it.isNotBlank() }

        coroutineScope {
            launch {
                sizeCache.preload(repos.map { it.id }, ::fetchFileSizes) { _, _ ->
                    send(repos.flatMap(::toModelInfoList))
                }
            }
            launch {
                avatarCache.preload(providers, ::fetchAvatarUrl) { _, _ ->
                    send(repos.flatMap(::toModelInfoList))
                }
            }
        }
    }

    private fun fetchRepos(query: String): List<ParsedRepo> {
        val json = http.fetchArray(HuggingFaceEndpoints.search(query)) ?: return emptyList()

        return json.mapObjects { repo ->
            val id = repo.optString("id").takeIf { it.isNotBlank() } ?: return@mapObjects null
            val fileNames = repo.optJSONArray("siblings")?.mapObjects { sibling ->
                sibling.optString("rfilename").takeIf { it.endsWith(".gguf", ignoreCase = true) }
            }.orEmpty()

            if (fileNames.isEmpty()) null else ParsedRepo(id, fileNames)
        }
    }

    private fun fetchFileSizes(repoId: String): Map<String, Long> {
        val json = http.fetchArray(HuggingFaceEndpoints.fileTree(repoId)) ?: return emptyMap()

        return json.mapObjects { file ->
            val path = file.optString("path").takeIf { it.isNotBlank() } ?: return@mapObjects null
            val size = file.optLong("size", -1L).takeIf { it > 0 } ?: return@mapObjects null
            path to size
        }.toMap()
    }

    private fun fetchAvatarUrl(provider: String): String {
        val overview = http.fetchObject(HuggingFaceEndpoints.organizationOverview(provider))
            ?: http.fetchObject(HuggingFaceEndpoints.userOverview(provider))
        return overview?.optString("avatarUrl").orEmpty()
    }

    private fun toModelInfoList(repo: ParsedRepo): List<ModelInfo> {
        val sizes = sizeCache[repo.id] ?: emptyMap()
        val iconUrl = avatarCache[repo.id.substringBefore('/')]?.takeIf { it.isNotBlank() }
        return repo.fileNames.map { fileName ->
            ModelInfo(
                id = "${repo.id}/$fileName",
                displayName = "${repo.id} — $fileName",
                fileName = fileName.substringAfterLast('/'),
                sizeBytes = sizes[fileName],
                sourceType = ModelSourceType.HUGGINGFACE,
                downloadUrl = HuggingFaceEndpoints.downloadUrl(repo.id, fileName),
                quantization = parseQuantization(fileName),
                localPath = null,
                providerIconUrl = iconUrl,
            )
        }
    }

    private class ParsedRepo(val id: String, val fileNames: List<String>)
}
