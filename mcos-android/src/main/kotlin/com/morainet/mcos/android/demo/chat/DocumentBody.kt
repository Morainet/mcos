package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.shell.ChatDocument

/** Only align contiguous rectangular excerpts. Keep sparse and multi-sheet sources intact. */
internal fun spreadsheetRows(doc: ChatDocument): List<List<String>>? {
    if (!doc.name.endsWith(".xlsx", ignoreCase = true) || doc.truncated) return null
    val lines = doc.text.lines()
    if (lines.size !in 3..101 || lines.first() != "[sheet1]") return null
    val rows = lines.drop(1).mapIndexed { index, line ->
        val cells = line.trimEnd('\t').split('\t')
        if (cells.size !in 2..8) return null
        cells.mapIndexed { col, text ->
            val label = ('A' + col).toString() + (index + 1) + "="
            if (!text.startsWith(label)) return null
            text.removePrefix(label)
        }
    }
    return rows.takeIf { rows.all { it.size == rows.first().size } }
}

@Composable
internal fun DocumentBody(document: ChatDocument) {
    val rows = remember(document) { spreadsheetRows(document) }
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.outlineVariant), color = colors.surface) {
        SelectionContainer {
            if (rows == null) {
                Text(document.text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val width = (maxWidth / rows.first().size).coerceAtLeast(100.dp)
                    Column(Modifier.horizontalScroll(rememberScrollState())) {
                        rows.forEachIndexed { i, cells ->
                            if (i > 0) HorizontalDivider(color = colors.outlineVariant, thickness = .5.dp)
                            Row(Modifier.background(if (i == 0) colors.surfaceVariant else Color.Transparent)) {
                                cells.forEach {
                                    Text(it, Modifier.width(width).padding(horizontal = 14.dp, vertical = 11.dp),
                                        style = if (i == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
