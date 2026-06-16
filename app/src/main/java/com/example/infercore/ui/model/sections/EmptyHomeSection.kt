package com.example.infercore.ui.model.sections

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.components.EmptyState
import com.example.infercore.ui.icons.AppIcons

fun LazyListScope.emptyHomeSection(visible: Boolean, topGap: Dp) {
    if (!visible) return
    item(key = "empty") {
        Spacer(Modifier.height(topGap))
        EmptyState(
            icon = AppIcons.Search,
            title = "Get started",
            description = "Search Hugging Face, paste a URL, or import a model from your device.",
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
