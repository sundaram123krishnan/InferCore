package com.example.infercore.data.model.storage

import com.example.infercore.data.model.serialization.ModelInfoDto
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ManifestStore @Inject constructor(layout: StorageLayout) {

    private val store = jsonFileStore<Map<String, ModelInfoDto>>(
        file = File(layout.metadataDir, FILE_NAME),
        empty = emptyMap(),
    )

    fun all(): Map<String, ModelInfoDto> = store.read()

    fun put(storedName: String, record: ModelInfoDto) = store.update { it + (storedName to record) }

    fun remove(storedName: String) = store.update { it - storedName }

    private companion object {
        private const val FILE_NAME = "manifest.json"
    }
}
