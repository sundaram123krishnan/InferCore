package com.example.infercore.data.model.storage

import com.example.infercore.data.model.serialization.toDto
import com.example.infercore.data.model.serialization.toDomain
import com.example.infercore.data.model.serialization.toParts
import com.example.infercore.domain.model.DownloadPart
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

    private fun uuidFor(modelId: String): String =
        UUID.nameUUIDFromBytes(modelId.toByteArray()).toString()

    override fun storedName(modelId: String): String = "${uuidFor(modelId)}.gguf"

    override fun resolve(storedName: String): File = File(modelsDir, storedName)

    override fun storedAuxPath(modelId: String, part: DownloadPart): String =
        File(layout.auxDir, "${part.name.lowercase()}-${uuidFor(modelId)}.gguf").absolutePath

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
                records[file.name]?.let { dto ->
                    val aux = dto.auxiliaryPaths.toParts().filterValues { File(it).isFile }
                    dto.toDomain(
                        localPath = file.absolutePath,
                        fallbackSizeBytes = file.length(),
                        auxiliaryPaths = aux,
                    )
                } ?: file.toSideloadedInfo()
            }
            .sortedBy { it.displayName.lowercase() }
    }

    override fun delete(model: ModelInfo): Boolean {
        val storedName = model.localPath?.let { File(it).name } ?: storedName(model.id)
        File(modelsDir, "$storedName.part").delete()
        val target = resolve(storedName)
        val deleted = target.isFile && target.delete()

        deleteOwnedAux(model.auxiliaryPaths.values)
        manifest.remove(storedName)
        return deleted
    }

    private fun deleteOwnedAux(paths: Collection<String>) {
        paths.forEach { path ->
            val file = File(path)
            if (file.isFile && file.parentFile?.absolutePath == layout.auxDir.absolutePath) {
                file.delete()
            }
        }
    }

    override fun partFiles(): List<File> =
        modelsDir.listFiles { file ->
            file.isFile && file.name.endsWith(".part", ignoreCase = true)
        }?.toList() ?: emptyList()
}
