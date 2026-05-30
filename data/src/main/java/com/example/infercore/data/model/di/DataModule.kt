package com.example.infercore.data.model.di

import com.example.infercore.data.model.ModelsDownloadImpl
import com.example.infercore.data.model.catalog.HuggingFaceApi
import com.example.infercore.data.model.storage.ModelStorageImpl
import com.example.infercore.domain.model.ModelCatalogApi
import com.example.infercore.domain.model.ModelStorage
import com.example.infercore.domain.model.ModelsDownload
import android.content.Context
import com.example.infercore.services.download.DownloadController
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindModelsDownload(impl: ModelsDownloadImpl): ModelsDownload

    @Binds
    @Singleton
    abstract fun bindDownloadController(impl: ModelsDownloadImpl): DownloadController

    @Binds
    @Singleton
    abstract fun bindModelCatalogApi(impl: HuggingFaceApi): ModelCatalogApi

    @Binds
    @Singleton
    abstract fun bindModelStorage(impl: ModelStorageImpl): ModelStorage

    companion object {
        private const val CATALOG_CACHE_BYTES = 5L * 1024 * 1024
        private const val CATALOG_MAX_AGE_SECONDS =
            600 // TODO: Not sure if it's good to stale it for 10 mins

        @Provides
        @Singleton
        fun provideOkHttp(@ApplicationContext context: Context): OkHttpClient =
            OkHttpClient.Builder()
                .cache(Cache(File(context.cacheDir, "http_catalog"), CATALOG_CACHE_BYTES))
                .addNetworkInterceptor(catalogCacheInterceptor())
                .connectTimeout(30, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS)
                .writeTimeout(30, TimeUnit.SECONDS).retryOnConnectionFailure(true).build()

        private fun catalogCacheInterceptor() = Interceptor { chain ->
            val request = chain.request()
            val response = chain.proceed(request)
            val cacheable = request.method == "GET" && request.url.encodedPath.startsWith("/api/")
            val cacheControl =
                if (cacheable) "public, max-age=$CATALOG_MAX_AGE_SECONDS" else "no-store"
            response.newBuilder().header("Cache-Control", cacheControl).build()
        }
    }
}
