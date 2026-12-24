package com.morainet.mcos.android.demo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R

private val ToolbarTarget = 48.dp

/** Shared window insets and content margins for the Android workspace routes. */
@Composable
internal fun McosPage(
    maxWidth: Dp = Dp.Infinity,
    background: Color = MaterialTheme.colorScheme.background,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = maxWidth).fillMaxSize()
                    .padding(horizontal = McosSpace.xl, vertical = McosSpace.md),
                content = content,
            )
        }
    }
}

/** A centered title with equal navigation space, or an inline field for search routes. */
@Composable
internal fun McosToolbar(
    title: String? = null,
    navigation: @Composable () -> Unit = { Spacer(Modifier.width(ToolbarTarget)) },
    actions: @Composable () -> Unit = { Spacer(Modifier.width(ToolbarTarget)) },
    field: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = ToolbarTarget),
        horizontalArrangement = Arrangement.spacedBy(McosSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigation()
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (field != null) {
                field()
            } else if (title != null) {
                Text(
                    title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

@Composable
internal fun McosToolbarButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
) {
    IconButton(onClick = onClick, enabled = enabled, colors = colors, modifier = Modifier.size(ToolbarTarget)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun McosToolbarBack(
    onClick: () -> Unit,
    label: String = stringResource(R.string.workspace_back),
) {
    McosToolbarButton(Icons.AutoMirrored.Filled.ArrowBack, label, onClick)
}
