package com.example.infercore.ui.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.ui.components.InferCoreCard
import com.example.infercore.ui.components.ScreenScaffold
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.tools.components.ToolReloadBar
import com.example.infercore.ui.tools.components.ToolToggleRow

@Composable
fun ToolSelectionScreen(
    onReloadModel: () -> Unit, modifier: Modifier = Modifier,
    viewModel: ToolSelectionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        ScreenScaffold(
            title = "Tools",
            subtitle = "Pick the tools your model can call. Each one is loaded with the model.",
            modifier = Modifier.weight(1f),
        ) {
            toolSelectionContent(state = uiState, onToggle = viewModel::setEnabled)
        }
        AnimatedVisibility(
            visible = uiState.reload != ToolReloadStatus.UpToDate,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            ToolReloadBar(status = uiState.reload, onReload = onReloadModel)
        }
    }
}

private fun LazyListScope.toolSelectionContent(
    state: ToolSelectionUiState,
    onToggle: (ToolId, Boolean) -> Unit,
) {
    if (state.tools.isEmpty()) {
        item(key = "empty") {
            Text(
                text = "No tools are available.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    item(key = "section_label") {
        Text(
            text = "AVAILABLE TOOLS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(
                start = InferCoreTheme.dimens.spaceXs, top = InferCoreTheme.dimens.spaceXs
            ),
        )
    }
    items(state.tools, key = { it.id.value }) { tool ->
        InferCoreCard(modifier = Modifier.fillMaxWidth()) {
            ToolToggleRow(
                tool = tool,
                onToggle = { enabled -> onToggle(tool.id, enabled) },
            )
        }
    }
}
