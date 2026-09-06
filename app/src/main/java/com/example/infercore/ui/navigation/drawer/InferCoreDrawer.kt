package com.example.infercore.ui.navigation.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.ui.navigation.drawer.sections.ChatHistorySection
import com.example.infercore.ui.navigation.drawer.sections.DrawerComponent
import com.example.infercore.ui.navigation.drawer.sections.DrawerSection
import com.example.infercore.ui.navigation.drawer.sections.HeaderSection
import com.example.infercore.ui.navigation.drawer.sections.ModelPickerSection
import com.example.infercore.ui.navigation.drawer.sections.NavItemSection
import com.example.infercore.ui.navigation.drawer.sections.PrimaryButtonSection
import com.example.infercore.ui.navigation.drawer.sections.drawerSections
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreDrawer(
    modifier: Modifier = Modifier,
    state: DrawerUiState,
    onAction: (DrawerAction) -> Unit,
    sections: List<DrawerSection> = drawerSections,
) {
    val dimens = InferCoreTheme.dimens
    val colors = InferCoreTheme.colors
    val divider = @Composable { HorizontalDivider(color = colors.divider) }

    Column(
        modifier = modifier
            .width(dimens.drawerWidth)
            .fillMaxHeight()
            .background(colors.drawerSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = dimens.spaceLg),
    ) {
        sections.forEachIndexed { index, section ->
            val sectionModifier = if (section.fillRemainingSpace) Modifier.weight(1f) else Modifier

            if (index > 0) divider()

            when (section.component) {
                DrawerComponent.Header -> HeaderSection(
                    title = section.label,
                    subtitle = section.subtitle.orEmpty(),
                )

                DrawerComponent.PrimaryButton -> PrimaryButtonSection(
                    label = section.label,
                    onClick = { section.action?.let(onAction) },
                )

                DrawerComponent.ModelPicker -> ModelPickerSection(
                    label = section.label,
                    chatModels = state.chatModels,
                    selectedModelPath = state.selectedModelPath,
                    inferenceState = state.inferenceState,
                    embeddingModel = state.embeddingModel,
                    embeddingModelReady = state.embeddingModelReady,
                    onModelSelected = { model -> onAction(DrawerAction.SelectModel(model)) },
                    onBrowseModels = { onAction(DrawerAction.OpenModels) },
                )

                DrawerComponent.ChatHistory -> ChatHistorySection(
                    label = section.label,
                    modifier = sectionModifier,
                )

                DrawerComponent.NavItem -> NavItemSection(
                    icon = section.icon,
                    label = section.label,
                    onClick = { section.action?.let(onAction) },
                )
            }
        }
    }
}
