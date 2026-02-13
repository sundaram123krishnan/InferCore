package com.example.infercore.data.repository

import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.model.LocalModelDataSource
import com.example.infercore.domain.model.ModelCatalog
import com.example.infercore.domain.model.ModelDownloadRequest
import com.example.infercore.domain.model.ModelDownloadTicket
import com.example.infercore.domain.model.ModelDownloader
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelQuery
import com.example.infercore.domain.model.ModelRepository

class DefaultModelRepository(
    private val catalog: ModelCatalog,
    private val localDataSource: LocalModelDataSource,
    private val downloader: ModelDownloader
) : ModelRepository {
    override suspend fun searchModels(query: ModelQuery): DataResult<List<ModelInfo>> {
        return catalog.searchModels(query)
    }

    override suspend fun getLocalModels(): DataResult<List<LocalModel>> {
        return localDataSource.getLocalModels()
    }

    override suspend fun downloadModel(
        request: ModelDownloadRequest
    ): DataResult<ModelDownloadTicket> {
        return downloader.download(request)
    }
}
