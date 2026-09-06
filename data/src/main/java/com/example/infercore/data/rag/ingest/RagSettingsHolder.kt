package com.example.infercore.data.rag.ingest

import com.example.infercore.domain.rag.RagSettings
import com.example.infercore.domain.rag.RagSettingsProvider
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory holder for [RagSettings]. Defaults come from the on-device RAG
 * literature (see [RagSettings]). A settings screen or DataStore can later drive
 * [update] to run the research ablations without touching the use cases.
 */
@Singleton
internal class RagSettingsHolder @Inject constructor() : RagSettingsProvider {

    @Volatile
    private var settings: RagSettings = RagSettings()

    override fun current(): RagSettings = settings

    fun update(transform: (RagSettings) -> RagSettings) {
        settings = transform(settings)
    }
}
