package com.example.infercore.data.model.storage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class StorageLayout @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    val modelsDir: File by lazy {
        val external = context.getExternalFilesDir("models")
        (external ?: File(context.filesDir, "models")).apply { mkdirs() }
    }

    val auxDir: File by lazy { File(modelsDir, "aux").apply { mkdirs() } }

    val metadataDir: File get() = modelsDir
}
