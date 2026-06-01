package com.example.infercore.data.model

import android.content.Context
import com.example.infercore.data.model.storage.DownloadMetaStore
import com.example.infercore.data.model.storage.DownloadStatus
import androidx.core.net.toUri
import com.example.infercore.data.model.transport.HttpDownloader
import com.example.infercore.data.model.transport.LocalFileImporter
import com.example.infercore.data.model.transport.resolveDisplayName
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelCatalogApi
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.ModelStorage
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.util.parseQuantization
import com.example.infercore.services.download.DownloadController
import com.example.infercore.services.download.DownloadNotifications
import com.example.infercore.services.download.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    override fun searchModels(query: String): Flow<List<ModelInfo>> = catalogApi.search(query)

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
                val raw = when (source) {
                    is ModelSource.Url -> httpDownloader.download(id, source, storedName)
                    is ModelSource.LocalFile ->
                        localImporter.import(id, source.uriString, storedName, source)
                }

                raw.collect { state ->
                    _activeDownloads.update { it + (id to state) }
                    when (state) {
                        is DownloadState.Downloading -> notifications.showItem(id, state)
                        is DownloadState.Completed -> {
                            storage.register(recordFor(state))
                            metaStore.remove(id)
                            _activeDownloads.update { it - id }
                            notifications.removeItem(id)
                            refreshInstalled()
                        }
                        is DownloadState.Failed -> {
                            metaStore.save(id, source, DownloadStatus.FAILED, state.message)
                            notifications.removeItem(id)
                        }
                        is DownloadState.Cancelled, is DownloadState.Starting -> Unit
                    }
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
        File("$stored.part.etag").delete()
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

    override fun cancelOne(id: String) = cancelDownload(id)

    override fun cancelAll() {
        activeJobs.keys.toList().forEach { cancelDownload(it) }
    }

    private fun recordFor(state: DownloadState.Completed): ModelInfo {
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
        )
    }

    private fun stopJob(id: String) {
        activeJobs.remove(id)?.cancel()
        httpDownloader.cancel(id)
    }

    private fun refreshInstalled() {
        _installedModels.value = storage.scan()
    }

    private fun stopServiceIfIdle() {
        if (activeJobs.isEmpty()) DownloadService.stop(context)
    }

    private fun indeterminateItem(id: String, source: ModelSource) =
        DownloadState.Downloading(id, source, bytesDone = 0L, totalBytes = 0L, mbps = 0.0)

    private fun ModelSource.withResolvedName(): ModelSource =
        if (this is ModelSource.LocalFile && fileName == null) {
            copy(fileName = context.contentResolver.resolveDisplayName(uriString.toUri()))
        } else {
            this
        }
}
