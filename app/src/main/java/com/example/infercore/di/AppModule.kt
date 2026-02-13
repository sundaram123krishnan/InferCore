package com.example.infercore.di

import android.content.Context
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.data.local.FileSystemLocalModelDataSource
import com.example.infercore.data.model.AndroidDownloadManagerModelDownloader
import com.example.infercore.data.model.HuggingFaceCatalog
import com.example.infercore.data.repository.DefaultModelRepository
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.model.LocalModelDataSource
import com.example.infercore.domain.model.ModelCatalog
import com.example.infercore.domain.model.ModelDownloader
import com.example.infercore.domain.model.ModelRepository
import com.example.infercore.nativebridge.JniInferenceEngine
import com.example.infercore.nativebridge.NativeInferenceEngine
import com.example.infercore.nativebridge.NativeInferenceGateway
import com.example.infercore.platform.AndroidDispatcherProvider
import com.example.infercore.platform.AndroidLogger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = AndroidDispatcherProvider

    @Provides
    @Named("ChatLogger")
    fun provideChatLogger(): Logger = AndroidLogger("ChatViewModel")

    @Provides
    @Named("ModelLogger")
    fun provideModelLogger(): Logger = AndroidLogger("ModelViewModel")

    @Provides
    @Named("DataLogger")
    fun provideDataLogger(): Logger = AndroidLogger("DataLayer")

    @Provides
    @Named("NativeLogger")
    fun provideNativeLogger(): Logger = AndroidLogger("NativeBridge")

    @Provides
    @Singleton
    fun provideModelCatalog(
        dispatchers: DispatcherProvider,
        @Named("DataLogger") logger: Logger
    ): ModelCatalog = HuggingFaceCatalog(
        accessToken = null,
        dispatchers = dispatchers,
        logger = logger
    )

    @Provides
    @Singleton
    fun provideModelDownloader(@ApplicationContext context: Context): ModelDownloader =
        AndroidDownloadManagerModelDownloader(context)

    @Provides
    @Singleton
    fun provideLocalModelDataSource(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
        @Named("DataLogger") logger: Logger
    ): LocalModelDataSource = FileSystemLocalModelDataSource(context, dispatchers, logger)

    @Provides
    @Singleton
    fun provideModelRepository(
        catalog: ModelCatalog,
        localModelDataSource: LocalModelDataSource,
        downloader: ModelDownloader
    ): ModelRepository = DefaultModelRepository(catalog, localModelDataSource, downloader)

    @Provides
    @Singleton
    fun provideNativeInferenceEngine(): NativeInferenceEngine = JniInferenceEngine()

    @Provides
    @Singleton
    fun provideInferenceGateway(
        engine: NativeInferenceEngine,
        @Named("NativeLogger") logger: Logger
    ): InferenceGateway = NativeInferenceGateway(engine, logger)
}
