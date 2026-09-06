package com.example.infercore.di

import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.rag.DocumentIndex
import com.example.infercore.domain.rag.DocumentIngestor
import com.example.infercore.domain.rag.DocumentSourceFactory
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.RagSettingsProvider
import com.example.infercore.domain.rag.RetrievalCache
import com.example.infercore.domain.rag.RetrievalRefiner
import com.example.infercore.domain.tools.Tool
import com.example.infercore.domain.usecase.rag.AddDocumentUseCase
import com.example.infercore.domain.usecase.rag.ObserveDocumentLibraryUseCase
import com.example.infercore.domain.usecase.rag.ObserveDocumentUseCase
import com.example.infercore.domain.usecase.rag.ObserveIngestProgressUseCase
import com.example.infercore.domain.usecase.rag.RemoveDocumentUseCase
import com.example.infercore.domain.usecase.rag.SearchDocumentsUseCase
import com.example.infercore.nativebridge.JniEmbeddingEngine
import com.example.infercore.nativebridge.NativeEmbeddingGateway
import com.example.infercore.tools.DocumentSearchTool
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import javax.inject.Named
import javax.inject.Singleton

/**
 * App-level RAG wiring — the seam between `:native` (the embedding gateway) and
 * `:data` (index, store, ingestor). The domain use cases are plain classes, so
 * they are `@Provides`-constructed here.
 */
@Module
@InstallIn(SingletonComponent::class)
object RagModule {

    @Provides
    @Singleton
    fun provideEmbeddingGateway(@Named("NativeLogger") logger: Logger): NativeEmbeddingGateway =
        NativeEmbeddingGateway(JniEmbeddingEngine(), logger)

    @Provides
    @Singleton
    fun bindEmbeddingGateway(gateway: NativeEmbeddingGateway): EmbeddingGateway = gateway

    @Provides
    fun provideSearchDocumentsUseCase(
        embeddings: EmbeddingGateway,
        index: DocumentIndex,
        refiner: RetrievalRefiner,
        settings: RagSettingsProvider,
        cache: RetrievalCache,
    ): SearchDocumentsUseCase = SearchDocumentsUseCase(embeddings, index, refiner, settings, cache)

    @Provides
    fun provideAddDocumentUseCase(
        ingestor: DocumentIngestor,
        sources: DocumentSourceFactory,
    ): AddDocumentUseCase = AddDocumentUseCase(ingestor, sources)

    @Provides
    fun provideRemoveDocumentUseCase(ingestor: DocumentIngestor): RemoveDocumentUseCase =
        RemoveDocumentUseCase(ingestor)

    @Provides
    fun provideObserveDocumentLibraryUseCase(store: DocumentStore): ObserveDocumentLibraryUseCase =
        ObserveDocumentLibraryUseCase(store)

    @Provides
    fun provideObserveDocumentUseCase(store: DocumentStore): ObserveDocumentUseCase =
        ObserveDocumentUseCase(store)

    @Provides
    fun provideObserveIngestProgressUseCase(ingestor: DocumentIngestor): ObserveIngestProgressUseCase =
        ObserveIngestProgressUseCase(ingestor)

    @Provides
    @ElementsIntoSet
    fun provideDocumentSearchTool(tool: DocumentSearchTool): Set<Tool> = setOf(tool)
}
