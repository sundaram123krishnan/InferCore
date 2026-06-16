package com.example.infercore.ui.model.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ModelImportActions(
    onPasteUrl: () -> Unit, onImportFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimens.spaceSm),
    ) {
        FilledTonalButton(onClick = onPasteUrl, modifier = Modifier.weight(1f)) {
            Icon(
                painterResource(AppIcons.Link),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(dimens.spaceXs))
            Text("Paste URL")
        }
        FilledTonalButton(onClick = onImportFile, modifier = Modifier.weight(1f)) {
            Icon(
                painterResource(AppIcons.FileOpen),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(dimens.spaceXs))
            Text("Import file")
        }
    }
}
