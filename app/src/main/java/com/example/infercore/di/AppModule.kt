package com.example.infercore.di

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.nativebridge.JniInferenceEngine
import com.example.infercore.nativebridge.NativeInferenceEngine
import com.example.infercore.nativebridge.NativeInferenceGateway
import com.example.infercore.platform.AndroidDispatcherProvider
import com.example.infercore.platform.AndroidLogger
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
    fun provideNativeInferenceEngine(): NativeInferenceEngine = JniInferenceEngine()

    @Provides
    @Singleton
    fun provideInferenceGateway(
        engine: NativeInferenceEngine,
        @Named("NativeLogger") logger: Logger
    ): InferenceGateway = NativeInferenceGateway(engine, logger)
}
