package com.example.infercore.ui.model.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.infercore.ui.components.InferCoreCard
import com.example.infercore.ui.theme.InferCoreTheme


@Composable
fun ModelCardScaffold(
    leading: @Composable () -> Unit, modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    trailing: (@Composable () -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dimens = InferCoreTheme.dimens
    InferCoreCard(modifier = modifier, border = border, color = containerColor) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimens.cardPadding)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                leading()
                Spacer(Modifier.width(dimens.spaceMd))
                Column(modifier = Modifier.weight(1f), content = content)
                if (trailing != null) {
                    Spacer(Modifier.width(dimens.spaceSm))
                    trailing()
                }
            }
            if (footer != null) {
                Spacer(Modifier.height(dimens.spaceSm))
                footer()
            }
        }
    }
}
