package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.shell.FieldText
import com.morainet.mcos.android.demo.shell.ToolResultField

@Composable
private fun FieldText.localized(): String = when {
    resource == null -> text
    text.isEmpty() -> stringResource(resource)
    else -> stringResource(resource, text)
}

@Composable
internal fun ToolResultCard(fields: List<ToolResultField>) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .background(colors.surfaceContainer, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 3.dp),
    ) {
        fields.forEachIndexed { index, field ->
            if (index > 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
            val value = field.value.localized()
            val notes = field.notes.map { it.localized() }.joinToString("  ·  ")
            BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 13.dp)) {
                val stacked = maxWidth < 248.dp * LocalDensity.current.fontScale || value.length > 18
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(field.label), style = type.bodyMedium)
                        if (stacked) Text(value, style = type.titleMedium)
                        if (notes.isNotBlank()) Text(notes, style = type.bodySmall, color = colors.onSurfaceVariant)
                    }
                    if (!stacked) Text(value, style = type.titleMedium, textAlign = TextAlign.End)
                }
            }
        }
    }
}
