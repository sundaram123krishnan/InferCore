package com.example.infercore.data.model.transport

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

internal class ResumeRequest(val call: Call, val existingBytes: Long, val validator: String?) {

    fun resolveTotal(responseCode: Int, contentLength: Long): Pair<Long, Long> {
        val offset = if (responseCode == 206) existingBytes else 0L
        val total = if (contentLength > 0) contentLength + offset else -1L
        return offset to total
    }
}

internal fun resolveResume(okHttp: OkHttpClient, partFile: File, etagFile: File, url: String): ResumeRequest {
    val existingBytes = if (partFile.exists()) partFile.length() else 0L
    val validator = if (existingBytes > 0 && etagFile.isFile) {
        etagFile.readText().trim().ifBlank { null }
    } else {
        null
    }
    val request = Request.Builder().url(url).apply {
        if (existingBytes > 0) {
            header("Range", "bytes=$existingBytes-")
            if (validator != null) header("If-Range", validator)
        }
    }.build()
    return ResumeRequest(okHttp.newCall(request), existingBytes, validator)
}
