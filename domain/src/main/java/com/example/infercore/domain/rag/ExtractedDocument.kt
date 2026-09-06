package com.example.infercore.domain.rag

/**
 * Plain text pulled out of a source file, plus any structure the extractor
 * recovered. Chunkers must work from [text] alone; [sections] only enables
 * heading-aware chunking when [ChunkingConfig.preferStructuralBoundaries] is on.
 */
data class ExtractedDocument(
    val title: String,
    val format: DocumentFormat,
    val text: String,
    val sections: List<DocumentSection> = emptyList(),
) {
    val hasText: Boolean get() = text.isNotBlank()
}

/**
 * A heading and the character range of the body beneath it within
 * [ExtractedDocument.text]. [headingPath] joins nested headings, e.g.
 * `"Setup > Building the native library"`.
 */
data class DocumentSection(
    val headingPath: String,
    val charStart: Int,
    val charEnd: Int,
)
