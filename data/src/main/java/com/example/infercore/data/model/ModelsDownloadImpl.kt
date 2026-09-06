package com.example.infercore.data.model

import android.content.Context
import com.example.infercore.data.model.storage.DownloadMetaStore
import com.example.infercore.data.model.storage.DownloadStatus
import androidx.core.net.toUri
import com.example.infercore.data.model.transport.HttpDownloader
import com.example.infercore.data.model.transport.LocalFileImporter
import com.example.infercore.data.model.transport.resolveDisplayName
import com.example.infercore.domain.model.DownloadPart
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelCatalogApi
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.ModelModality
import com.example.infercore.domain.model.ModelStorage
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.model.PartProgress
import com.example.infercore.domain.model.modality
import com.example.infercore.domain.util.parseQuantization
import com.example.infercore.services.download.DownloadController
import com.example.infercore.services.download.DownloadNotifications
import com.example.infercore.services.download.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ModelsDownloadImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val catalogApi: ModelCatalogApi,
    private val storage: ModelStorage,
    private val httpDownloader: HttpDownloader,
    private val localImporter: LocalFileImporter,
    private val metaStore: DownloadMetaStore,
    private val notifications: DownloadNotifications,
) : ModelsDownload, DownloadController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _installedModels = MutableStateFlow(storage.scan())
    override val installedModels: StateFlow<List<ModelInfo>> = _installedModels.asStateFlow()

    private val _activeDownloads = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    override val activeDownloads: StateFlow<Map<String, DownloadState>> = _activeDownloads.asStateFlow()

    init {
        scope.launch { _activeDownloads.value = metaStore.restoreAll() }
    }

    override fun searchModels(query: String): Flow<List<ModelInfo>> =
        catalogApi.search(query).map { remote -> remote.filterNot { it.modality == ModelModality.EMBEDDING } }

    override fun acquire(source: ModelSource) {
        val id = source.id
        if (activeJobs.containsKey(id)) return
        val storedName = storage.storedName(id)

        activeJobs[id] = scope.launch {
            val source = source.withResolvedName()
            metaStore.save(id, source, DownloadStatus.ACTIVE)
            _activeDownloads.update { it + (id to DownloadState.Starting(id, source)) }
            notifications.showItem(id, indeterminateItem(id, source))
            DownloadService.start(context)

            try {
                when (source) {
                    is ModelSource.Url -> runUrlAcquire(id, source, storedName)
                    is ModelSource.LocalFile -> runImportAcquire(id, source, storedName)
                }
            } finally {
                activeJobs.remove(id)
                stopServiceIfIdle()
            }
        }
    }

    override fun cancelDownload(id: String) {
        val current = _activeDownloads.value[id] ?: return
        stopJob(id)
        _activeDownloads.update { it + (id to DownloadState.Cancelled(id, current.source)) }
        metaStore.save(id, current.source, DownloadStatus.CANCELLED)
        notifications.removeItem(id)
        stopServiceIfIdle()
    }

    override fun resumeDownload(id: String) {
        val source = _activeDownloads.value[id]?.source ?: return
        acquire(source)
    }

    override fun dismissDownload(id: String) {
        stopJob(id)
        metaStore.remove(id)
        // remove the part files
        val stored = storage.resolve(storage.storedName(id)).path
        File("$stored.part").delete()
        DownloadPart.entries.filter { it != DownloadPart.Model }.forEach { part ->
            val aux = storage.storedAuxPath(id, part)
            File("$aux.part").delete()
            File(aux).delete()
        }
        _activeDownloads.update { it - id }
        notifications.removeItem(id)
        stopServiceIfIdle()
    }

    override fun delete(info: ModelInfo): Boolean {
        stopJob(info.id)
        metaStore.remove(info.id)
        notifications.removeItem(info.id)
        val deleted = storage.delete(info)
        refreshInstalled()
        return deleted
    }

    private suspend fun runUrlAcquire(id: String, source: ModelSource.Url, storedName: String) {
        val auxUrls = (source as? ModelSource.Url.HuggingFace)?.info?.auxiliaryUrls.orEmpty()
        val expected = buildSet {
            add(DownloadPart.Model)
            addAll(auxUrls.keys)
        }
        val progress = CombinedProgress(id, source, expected)

        coroutineScope {
            val modelPart = async { collectPart(id, source, storedName, progress, DownloadPart.Model) }
            val auxParts = auxUrls.map { (part, url) ->
                val name = File(storage.storedAuxPath(id, part)).relativeTo(storage.modelsDir).path
                part to async {
                    collectPart(auxDownloadId(id, part), ModelSource.Url.External(url), name, progress, part)
                }
            }

            when (val model = modelPart.await()) {
                is DownloadState.Completed -> {
                    val auxPaths = auxParts.mapNotNull { (part, deferred) ->
                        (deferred.await() as? DownloadState.Completed)?.let { part to storage.storedAuxPath(id, part) }
                    }.toMap()
                    finishCompleted(id, model, auxPaths)
                }
                is DownloadState.Failed -> {
                    auxParts.forEach { it.second.cancel() }
                    finishFailed(id, source, model.message)
                }
                else -> auxParts.forEach { it.second.cancel() }
            }
        }
    }

    private suspend fun runImportAcquire(id: String, source: ModelSource.LocalFile, storedName: String) {
        localImporter.import(id, source.uriString, storedName, source).collect { state ->
            when (state) {
                is DownloadState.Downloading -> {
                    _activeDownloads.update { it + (id to state) }
                    notifications.showItem(id, state)
                }
                is DownloadState.Completed -> finishCompleted(id, state, auxPaths = emptyMap())
                is DownloadState.Failed -> finishFailed(id, source, state.message)
                is DownloadState.Cancelled, is DownloadState.Starting -> Unit
            }
        }
    }

    private suspend fun collectPart(
        downloadId: String, source: ModelSource.Url, storedName: String,
        progress: CombinedProgress, part: DownloadPart,
    ): DownloadState {
        var outcome: DownloadState = DownloadState.Failed(downloadId, source, "No result")
        httpDownloader.download(downloadId, source, storedName, part).collect { state ->
            when (state) {
                is DownloadState.Downloading -> {
                    val combined = progress.update(part, state.bytesDone, state.totalBytes, state.mbps)
                    if (combined != null) {
                        _activeDownloads.update { it + (combined.id to combined) }
                        notifications.showItem(combined.id, combined)
                    }
                }
                is DownloadState.Completed -> outcome = state
                is DownloadState.Failed -> outcome = state
                is DownloadState.Cancelled, is DownloadState.Starting -> Unit
            }
        }
        return outcome
    }

    private fun finishCompleted(
        id: String, model: DownloadState.Completed, auxPaths: Map<DownloadPart, String>,
    ) {
        storage.register(recordFor(model, auxPaths))
        metaStore.remove(id)
        _activeDownloads.update { it - id }
        notifications.removeItem(id)
        refreshInstalled()
    }

    private fun finishFailed(id: String, source: ModelSource, message: String) {
        _activeDownloads.update { it + (id to DownloadState.Failed(id, source, message)) }
        metaStore.save(id, source, DownloadStatus.FAILED, message)
        notifications.removeItem(id)
    }

    private fun auxDownloadId(id: String, part: DownloadPart): String = "$id#${part.name}"

    private class CombinedProgress(
        private val id: String,
        private val source: ModelSource,
        private val expected: Set<DownloadPart>,
    ) {
        private val parts = HashMap<DownloadPart, PartProgress>()

        @Synchronized
        fun update(
            part: DownloadPart, done: Long, total: Long, mbps: Double,
        ): DownloadState.Downloading? {
            parts[part] = PartProgress(part, done, total, mbps)
            if (!parts.keys.containsAll(expected)) return null
            return DownloadState.Downloading(
                id = id,
                source = source,
                parts = parts.values.sortedBy { it.part.ordinal },
            )
        }
    }

    override fun cancelOne(id: String) = cancelDownload(id)

    override fun cancelAll() {
        activeJobs.keys.toList().forEach { cancelDownload(it) }
    }

    private fun recordFor(
        state: DownloadState.Completed, auxPaths: Map<DownloadPart, String> = emptyMap(),
    ): ModelInfo {
        val source = state.source
        val hf = (source as? ModelSource.Url.HuggingFace)?.info
        return ModelInfo(
            id = state.id,
            displayName = hf?.displayName ?: state.fileName,
            fileName = state.fileName,
            sizeBytes = File(state.localPath).length().takeIf { it > 0 },
            sourceType = hf?.sourceType,
            downloadUrl = (source as? ModelSource.Url)?.url,
            quantization = hf?.quantization ?: parseQuantization(state.fileName),
            localPath = state.localPath,
            providerIconUrl = hf?.providerIconUrl,
            auxiliaryUrls = hf?.auxiliaryUrls.orEmpty(),
            auxiliaryPaths = auxPaths,
            declaredModality = hf?.declaredModality,
        )
    }

    private fun stopJob(id: String) {
        activeJobs.remove(id)?.cancel()
        httpDownloader.cancel(id)
        DownloadPart.entries.filter { it != DownloadPart.Model }.forEach {
            httpDownloader.cancel(auxDownloadId(id, it))
        }
    }

    private fun refreshInstalled() {
        _installedModels.value = storage.scan()
    }

    private fun stopServiceIfIdle() {
        if (activeJobs.isEmpty()) DownloadService.stop(context)
    }

    private fun indeterminateItem(id: String, source: ModelSource) =
        DownloadState.Downloading(id, source, listOf(PartProgress(DownloadPart.Model, 0L, 0L, 0.0)))

    private fun ModelSource.withResolvedName(): ModelSource =
        if (this is ModelSource.LocalFile && fileName == null) {
            copy(fileName = context.contentResolver.resolveDisplayName(uriString.toUri()))
        } else {
            this
        }
}
