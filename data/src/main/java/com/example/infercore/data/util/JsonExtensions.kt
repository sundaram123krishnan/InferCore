package com.example.infercore.data.util

import org.json.JSONArray

fun JSONArray.toStringList(): List<String> {
    val list = mutableListOf<String>()
    for (index in 0 until length()) {
        list.add(optString(index))
    }
    return list
}
