package com.example.infercore.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.infercore.domain.tools.Tool
import com.example.infercore.domain.tools.ToolDefinition
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.tools.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.net.toUri

data class IntentToolSpec(
    val name: String,
    val description: String,
    val parametersJsonSchema: String,
    val action: String,
    val dataArg: String? = null,
    val dataPrefix: String = "",
    val successMessage: String = "Done.",
    val flags: Int = Intent.FLAG_ACTIVITY_NEW_TASK,
)

class IntentTool(
    private val context: Context,
    private val spec: IntentToolSpec,
) : Tool {

    override val definition =
        ToolDefinition(ToolId(spec.name), spec.description, spec.parametersJsonSchema)

    override suspend fun execute(argumentsJson: String): ToolResult =
        withContext(Dispatchers.Main) {
            runCatching {
                val intent = Intent(spec.action).addFlags(spec.flags)
                spec.dataArg?.let { arg ->
                    ToolArguments.parse(argumentsJson).string(arg)?.let { value ->
                        intent.data = (spec.dataPrefix + value).toUri()
                    }
                }
                context.startActivity(intent)
                ToolResult.Success(spec.successMessage)
            }.getOrElse { ToolResult.Failure("Couldn't run ${spec.name}: ${it.message}") }
        }
}
