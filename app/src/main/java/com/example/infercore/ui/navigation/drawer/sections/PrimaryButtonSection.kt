package com.example.infercore.ui.navigation.drawer.sections

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun PrimaryButtonSection(label: String, onClick: () -> Unit) {
    val dimens = InferCoreTheme.dimens
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.spaceLg),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        shape = InferCoreTheme.shapes.button,
    ) {
        Icon(
            painter = painterResource(AppIcons.Add),
            contentDescription = null,
            modifier = Modifier.size(dimens.iconSizeMd),
        )
        Spacer(Modifier.width(dimens.spaceSm))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
    Spacer(Modifier.height(dimens.spaceLg))
}
