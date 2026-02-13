package com.example.infercore.domain.usecase.model

import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.ModelDownloadRequest
import com.example.infercore.domain.model.ModelDownloadTicket
import com.example.infercore.domain.model.ModelRepository

class DownloadModelUseCase(private val repository: ModelRepository) {
    suspend operator fun invoke(request: ModelDownloadRequest): DataResult<ModelDownloadTicket> {
        return repository.downloadModel(request)
    }
}
