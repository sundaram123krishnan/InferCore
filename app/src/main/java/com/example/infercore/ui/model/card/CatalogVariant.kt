package com.example.infercore.ui.model.card


sealed interface CatalogVariant {
    data object Standard : CatalogVariant

    data object ToolCall : CatalogVariant
}
