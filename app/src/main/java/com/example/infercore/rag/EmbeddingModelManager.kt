package com.example.infercore.rag

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.model.classified
import com.example.infercore.domain.model.embeddingModel
import com.example.infercore.domain.rag.RagSettingsProvider
import com.example.infercore.nativebridge.NativeEmbeddingGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Keeps the [NativeEmbeddingGateway] in sync with the installed embedding model:
 * loads it once it is downloaded, unloads it if it is deleted. Started from
 * [com.example.infercore.InferCoreApplication].
 */
@Singleton
class EmbeddingModelManager @Inject constructor(
    private val gateway: NativeEmbeddingGateway,
    private val modelsDownload: ModelsDownload,
    private val settings: RagSettingsProvider,
    private val dispatchers: DispatcherProvider,
    @param:Named("NativeLogger") private val logger: Logger,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)

    fun start() {
        scope.launch {
            modelsDownload.installedModels
                .map { models -> models.classified().embeddingModel }
                .distinctUntilChanged { old, new -> old?.localPath == new?.localPath }
                .collect(::reconcile)
        }
    }

    private suspend fun reconcile(model: InstalledModel.Embedding?) {
        val path = model?.localPath
        when {
            path == null -> if (gateway.isReady.value) {
                logger.i("embedding model removed — unloading")
                gateway.unload()
            }

            !gateway.isReady.value -> {
                logger.i("loading embedding model: ${model.info.displayName}")
                gateway.load(path, settings.current().embeddingDimension.value)
            }
        }
    }
}
