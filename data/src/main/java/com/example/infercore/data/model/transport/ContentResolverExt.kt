package com.example.infercore.data.model.transport

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns

internal fun ContentResolver.resolveDisplayName(uri: Uri): String? =
    queryColumn(uri, OpenableColumns.DISPLAY_NAME) { cursor, index -> cursor.getString(index) }
        ?.takeUnless { it.isBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')

internal fun ContentResolver.resolveSize(uri: Uri): Long? =
    queryColumn(uri, OpenableColumns.SIZE) { cursor, index -> cursor.getLong(index) }
        ?.takeIf { it > 0 }

private fun <T> ContentResolver.queryColumn(
    uri: Uri, column: String,
    read: (Cursor, Int) -> T,
): T? =
    query(uri, arrayOf(column), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val index = cursor.getColumnIndex(column)
        if (index >= 0) read(cursor, index) else null
    }
