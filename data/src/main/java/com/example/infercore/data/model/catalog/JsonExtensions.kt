package com.example.infercore.data.model.catalog

import org.json.JSONArray
import org.json.JSONObject

internal inline fun <R> JSONArray.mapObjects(transform: (JSONObject) -> R?): List<R> =
    (0 until length()).mapNotNull { i -> optJSONObject(i)?.let(transform) }
