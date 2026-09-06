package com.example.infercore.tools

import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.EmbeddingUnavailableException
import com.example.infercore.domain.rag.RetrievalResult
import com.example.infercore.domain.tools.Tool
import com.example.infercore.domain.tools.ToolDefinition
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.tools.ToolResult
import com.example.infercore.domain.usecase.rag.SearchDocumentsUseCase
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The retrieval half of RAG, exposed to the chat model as a function call. The
 * model decides when to invoke it (agentic gating — contribution C1); a freshly
 * attached document is passed as [FOCUS_ARG] to narrow the search.
 */
class DocumentSearchTool @Inject constructor(
    private val search: SearchDocumentsUseCase,
    private val documentStore: DocumentStore,
) : Tool {

    override val definition = ToolDefinition(
        id = ToolId(TOOL_ID),
        description =
            "Search the user's imported documents (notes, Markdown, PDFs) for passages relevant to a " +
                "question. Call this whenever the user asks about the content of their files or has just " +
                "attached a document. Returns numbered passages, each with its source — cite them as [1], [2].",
        parametersJsonSchema = SCHEMA,
    )

    override suspend fun execute(argumentsJson: String): ToolResult {
        val args = ToolArguments.parse(argumentsJson)
        val query = args.string("query")?.trim().orEmpty()
        if (query.isEmpty()) return ToolResult.Failure("`query` is required")

        val scope = args.string(FOCUS_ARG)?.let { resolveScope(it) }
        return try {
            format(search(query, scope))
        } catch (_: EmbeddingUnavailableException) {
            ToolResult.Failure(
                "The embedding model isn't loaded yet, so the user's documents can't be searched.",
            )
        }
    }

    private suspend fun resolveScope(titleFragment: String): Set<DocumentId>? {
        val fragment = titleFragment.trim().lowercase()
        if (fragment.isEmpty()) return null
        val matches = documentStore.observeAll().first()
            .filter { it.isSearchable && it.title.lowercase().contains(fragment) }
            .map { it.id }
            .toSet()
        return matches.ifEmpty { null }
    }

    private fun format(result: RetrievalResult): ToolResult {
        if (result.isEmpty) {
            return ToolResult.Success("No relevant passages were found in the user's documents.")
        }
        val body = buildString {
            append("Relevant passages from the user's documents. Cite as [n].\n")
            result.passages.forEachIndexed { index, passage ->
                append("\n[").append(index + 1).append("] ")
                append(passage.sourceTitle).append(" — ").append(passage.locationLabel).append('\n')
                append(passage.text.trim()).append('\n')
            }
        }
        return ToolResult.Success(body)
    }

    private companion object {
        const val TOOL_ID = "search_documents"
        const val FOCUS_ARG = "focus_document"

        val SCHEMA = """
            {
              "type": "object",
              "properties": {
                "query": {
                  "type": "string",
                  "description": "What to look for, as a natural-language question or keywords."
                },
                "focus_document": {
                  "type": "string",
                  "description": "Optional. Part of a document title to restrict the search to (e.g. the file the user just attached)."
                }
              },
              "required": ["query"]
            }
        """.trimIndent()
    }
}
