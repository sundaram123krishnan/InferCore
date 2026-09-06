package com.example.infercore

import android.app.Application
import com.example.infercore.rag.EmbeddingModelManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class InferCoreApplication : Application() {

    @Inject
    lateinit var embeddingModelManager: EmbeddingModelManager

    override fun onCreate() {
        super.onCreate()
        embeddingModelManager.start()
    }
}
