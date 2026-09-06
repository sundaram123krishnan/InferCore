package com.example.infercore.domain.rag

/**
 * Builds a [DocumentTextSource] from a picked URI string, keeping Android's
 * `Uri` / `ContentResolver` out of the domain and UI layers. Implemented in the
 * data layer.
 */
interface DocumentSourceFactory {

    /** `null` if the URI can't be read or its type is not a supported [DocumentFormat]. */
    fun fromUri(uri: String): DocumentTextSource?
}
