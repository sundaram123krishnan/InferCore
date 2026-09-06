package com.example.infercore.data.rag.source

import android.content.Context
import androidx.core.net.toUri
import com.example.infercore.domain.rag.DocumentSourceFactory
import com.example.infercore.domain.rag.DocumentTextSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ContentResolverSourceFactory @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DocumentSourceFactory {

    override fun fromUri(uri: String): DocumentTextSource? {
        val source = runCatching { ContentResolverDocumentSource.from(context, uri.toUri()) }.getOrNull()
        return source?.takeIf { it.format != null }
    }
}
