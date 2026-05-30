package com.example.infercore.data.model.catalog

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class JsonHttpClient @Inject constructor(private val okHttp: OkHttpClient) {

    fun fetchArray(url: HttpUrl): JSONArray? = request(url, ::JSONArray)

    fun fetchObject(url: HttpUrl): JSONObject? = request(url, ::JSONObject)

    private fun <T> request(url: HttpUrl, parse: (String) -> T): T? {
        val request = Request.Builder().url(url).build()
        val response = runCatching { okHttp.newCall(request).execute() }.getOrNull()
            ?: return null

        return response.use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return null
            runCatching { parse(body) }.getOrNull()
        }
    }
}
