package com.example.infercore.data.rag.di

import com.example.infercore.data.rag.cache.InMemoryRetrievalCache
import com.example.infercore.data.rag.catalog.DefaultEmbeddingModelRegistry
import com.example.infercore.data.rag.chunk.RecursiveDocumentChunker
import com.example.infercore.data.rag.extract.DocumentTextExtractors
import com.example.infercore.data.rag.index.FileDocumentStore
import com.example.infercore.data.rag.index.InMemoryDocumentIndex
import com.example.infercore.data.rag.ingest.DocumentIngestorImpl
import com.example.infercore.data.rag.ingest.RagSettingsHolder
import com.example.infercore.data.rag.refine.SentenceWindowRefiner
import com.example.infercore.data.rag.source.ContentResolverSourceFactory
import com.example.infercore.domain.rag.DocumentChunker
import com.example.infercore.domain.rag.DocumentIndex
import com.example.infercore.domain.rag.DocumentIngestor
import com.example.infercore.domain.rag.DocumentSourceFactory
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.DocumentTextExtractor
import com.example.infercore.domain.rag.EmbeddingModelRegistry
import com.example.infercore.domain.rag.RagSettingsProvider
import com.example.infercore.domain.rag.RetrievalCache
import com.example.infercore.domain.rag.RetrievalRefiner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Data-layer RAG bindings. The `EmbeddingGateway` and the domain use cases are
 * bound in `app` (it alone sees both `:native` and `:data`).
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class RagModule {

    @Binds
    @Singleton
    abstract fun bindDocumentIndex(impl: InMemoryDocumentIndex): DocumentIndex

    @Binds
    @Singleton
    abstract fun bindDocumentStore(impl: FileDocumentStore): DocumentStore

    @Binds
    @Singleton
    abstract fun bindTextExtractor(impl: DocumentTextExtractors): DocumentTextExtractor

    @Binds
    @Singleton
    abstract fun bindChunker(impl: RecursiveDocumentChunker): DocumentChunker

    @Binds
    @Singleton
    abstract fun bindRetrievalRefiner(impl: SentenceWindowRefiner): RetrievalRefiner

    @Binds
    @Singleton
    abstract fun bindDocumentIngestor(impl: DocumentIngestorImpl): DocumentIngestor

    @Binds
    @Singleton
    abstract fun bindRagSettingsProvider(impl: RagSettingsHolder): RagSettingsProvider

    @Binds
    @Singleton
    abstract fun bindDocumentSourceFactory(impl: ContentResolverSourceFactory): DocumentSourceFactory

    @Binds
    @Singleton
    abstract fun bindEmbeddingModelRegistry(impl: DefaultEmbeddingModelRegistry): EmbeddingModelRegistry

    @Binds
    @Singleton
    abstract fun bindRetrievalCache(impl: InMemoryRetrievalCache): RetrievalCache
}
