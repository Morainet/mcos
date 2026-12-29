package com.morainet.mcos.android.demo.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosRadius
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/** Keep Miuix indications and surface colors local to the controls that use them. */
@Composable
private fun McosControls(content: @Composable () -> Unit) {
    val dark = LocalMcosDarkTheme.current
    val palette = MaterialTheme.colorScheme
    val colors = remember(dark, palette) {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = palette.primary,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onSurface,
            surfaceContainer = palette.surface,
            onSurfaceContainer = palette.onSurface,
            onSurfaceVariantSummary = palette.onSurfaceVariant,
            onSurfaceVariantActions = palette.outline,
        )
    }
    MiuixTheme(colors = colors, content = content)
}

@Composable
internal fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    McosControls {
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = McosRadius.lg, content = content)
    }
}

/** Used inside SettingsGroup so every row shares the same theme and press feedback. */
@Composable
internal fun SettingsItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    BasicComponent(
        modifier = modifier,
        title = title,
        summary = description,
        startAction = leading,
        endActions = trailing,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        role = Role.Button,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
internal fun McosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    McosControls {
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
