package com.example.infercore.data.model.storage

import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.util.parseQuantization
import java.io.File

fun File.toSideloadedInfo(): ModelInfo = ModelInfo(
    id = "local:$name",
    displayName = nameWithoutExtension,
    fileName = name,
    sizeBytes = length(),
    sourceType = null,
    downloadUrl = null,
    quantization = parseQuantization(name),
    localPath = absolutePath,
)
