package com.example.infercore.di

import com.example.infercore.core.DefaultDispatcherProvider
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.AndroidLogger
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.InferenceManager
import com.example.infercore.model.HuggingFaceCatalog
import com.example.infercore.model.ModelCatalog
import com.example.infercore.model.ModelDownloader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideInferenceManager(): InferenceManager = InferenceManager()

    @Provides
    fun provideModelCatalog(): ModelCatalog = HuggingFaceCatalog()

    @Provides
    fun provideModelDownloader(): ModelDownloader = ModelDownloader.Noop

    @Provides
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider

    @Provides
    @Named("ChatLogger")
    fun provideChatLogger(): Logger = AndroidLogger("ChatViewModel")

    @Provides
    @Named("ModelLogger")
    fun provideModelLogger(): Logger = AndroidLogger("ModelViewModel")
}
