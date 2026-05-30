package com.example.infercore.data.model.storage

import com.example.infercore.data.model.serialization.toDto
import com.example.infercore.data.model.serialization.toDomain
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelStorage
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ModelStorageImpl @Inject constructor(
    private val layout: StorageLayout,
    private val manifest: ManifestStore,
) : ModelStorage {

    override val modelsDir: File get() = layout.modelsDir

    override fun storedName(modelId: String): String =
        "${UUID.nameUUIDFromBytes(modelId.toByteArray())}.gguf"

    override fun resolve(storedName: String): File = File(modelsDir, storedName)

    override fun register(info: ModelInfo) {
        val storedName = info.localPath?.let { File(it).name } ?: storedName(info.id)
        manifest.put(storedName, info.toDto())
    }

    override fun scan(): List<ModelInfo> {
        val records = manifest.all()
        val files = modelsDir.listFiles { file ->
            file.isFile && file.extension.equals("gguf", ignoreCase = true)
        } ?: return emptyList()

        return files
            .map { file ->
                records[file.name]
                    ?.toDomain(localPath = file.absolutePath, fallbackSizeBytes = file.length())
                    ?: file.toSideloadedInfo()
            }
            .sortedBy { it.displayName.lowercase() }
    }

    override fun delete(model: ModelInfo): Boolean {
        val storedName = model.localPath?.let { File(it).name } ?: storedName(model.id)
        File(modelsDir, "$storedName.part").delete()
        File(modelsDir, "$storedName.part.etag").delete()
        val target = resolve(storedName)
        val deleted = target.isFile && target.delete()

        manifest.remove(storedName)
        return deleted
    }

    override fun partFiles(): List<File> =
        modelsDir.listFiles { file ->
            file.isFile && file.name.endsWith(".part", ignoreCase = true)
        }?.toList() ?: emptyList()
}
