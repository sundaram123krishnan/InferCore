package com.example.infercore.data.model.transport

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

internal class ResumeRequest(val call: Call, val existingBytes: Long) {
    fun resolveTotal(responseCode: Int, contentLength: Long): Pair<Long, Long> {
        val offset = if (responseCode == 206) existingBytes else 0L
        val total = if (contentLength > 0) contentLength + offset else -1L
        return offset to total
    }
}

internal fun resolveResume(okHttp: OkHttpClient, partFile: File, url: String): ResumeRequest {
    val existingBytes = if (partFile.exists()) partFile.length() else 0L
    val request = Request.Builder().url(url).apply {
        if (existingBytes > 0) header("Range", "bytes=$existingBytes-")
    }.build()
    return ResumeRequest(okHttp.newCall(request), existingBytes)
}
