package com.example.infercore.data.local

import android.content.Context
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.model.DataError
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.model.LocalModelDataSource
import kotlinx.coroutines.withContext

class FileSystemLocalModelDataSource(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger
) : LocalModelDataSource {
    override suspend fun getLocalModels(): DataResult<List<LocalModel>> {
        return withContext(dispatchers.io) {
            try {
                val directory = context.filesDir
                if (!directory.exists() || !directory.isDirectory) {
                    return@withContext DataResult.Success(emptyList())
                }

                val models = directory.listFiles { file ->
                    file.isFile && isSupportedModel(file.name)
                }?.sortedBy { it.name.lowercase() }?.map { file ->
                    LocalModel(name = file.name, path = file.absolutePath)
                }.orEmpty()

                DataResult.Success(models)
            } catch (throwable: Throwable) {
                logger.e("Failed to scan local models", throwable)
                DataResult.Failure(DataError.Unknown(throwable.message ?: "Failed to scan models"))
            }
        }
    }

    private fun isSupportedModel(fileName: String): Boolean {
        val name = fileName.lowercase()
        return name.endsWith(".gguf") || name.endsWith(".pte")
    }
}
