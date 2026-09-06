package com.example.infercore.data.rag.source

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.example.infercore.data.model.transport.resolveDisplayName
import com.example.infercore.data.model.transport.resolveSize
import com.example.infercore.domain.rag.DocumentTextSource
import java.io.IOException
import java.io.InputStream

/**
 * A [DocumentTextSource] backed by a SAF `content://` Uri. The app takes a
 * persistable read permission on the Uri before constructing this so the
 * stream stays readable across process death during a long ingest.
 */
internal class ContentResolverDocumentSource private constructor(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val displayName: String,
    override val declaredMimeType: String?,
    override val sizeBytes: Long,
) : DocumentTextSource {

    override fun openStream(): InputStream =
        resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")

    companion object {
        fun from(context: Context, uri: Uri): ContentResolverDocumentSource {
            val resolver = context.contentResolver
            return ContentResolverDocumentSource(
                resolver = resolver,
                uri = uri,
                displayName = resolver.resolveDisplayName(uri)
                    ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "document" },
                declaredMimeType = resolver.getType(uri),
                sizeBytes = resolver.resolveSize(uri) ?: -1L,
            )
        }
    }
}
