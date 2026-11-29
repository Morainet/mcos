package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.records.InspectionTask
import com.morainet.mcos.android.demo.shell.MAX_CHAT_IMAGES_PER_MESSAGE
import com.morainet.mcos.android.demo.ui.IconBadge
import com.morainet.mcos.android.demo.ui.PageHeader
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsNavigationRow

@Composable
internal fun TaskMenu(
    canRunSample: Boolean,
    onChangeDarkTheme: (Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenModelSettings: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onRunSample: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            PageHeader("Workspace")
            SettingsGroup {
                SettingsNavigationRow("Task history", Icons.Default.History, onOpenHistory)
                SettingsDivider()
                SettingsNavigationRow("Model settings", Icons.Default.Tune, onOpenModelSettings)
                SettingsDivider()
                SettingsNavigationRow("Capabilities", Icons.Default.Extension, onOpenCapabilities)
            }
            Spacer(Modifier.height(McosSpace.lg))
            SettingsGroup {
                InspectionPreset(enabled = canRunSample, onClick = onRunSample)
                SettingsDivider()
                DarkModeRow(onChangeDarkTheme)
            }
        }
    }
}

@Composable
private fun DarkModeRow(onChangeDarkTheme: (Boolean) -> Unit) {
    val dark = LocalMcosDarkTheme.current
    val palette = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = dark, role = Role.Switch, onValueChange = onChangeDarkTheme)
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(Icons.Default.Palette, palette.primary, size = 30, iconSize = 16)
        Text("Dark mode", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = dark,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.tertiary,
                checkedThumbColor = palette.onTertiary,
                uncheckedTrackColor = palette.surfaceContainerHigh,
                uncheckedBorderColor = palette.outlineVariant,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickTasksSheet(
    canRunSample: Boolean,
    canAttachImage: Boolean,
    onDismiss: () -> Unit,
    onAttachImage: () -> Unit,
    onRunSample: () -> Unit,
) {
    val dark = LocalMcosDarkTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        // Material's sheet window defaults to the device theme.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        if (window != null) {
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(start = McosSpace.xl, end = McosSpace.xl, bottom = McosSpace.xxl),
            verticalArrangement = Arrangement.spacedBy(McosSpace.lg),
        ) {
            Text("Quick tasks", style = MaterialTheme.typography.titleLarge)
            SettingsGroup {
                SettingsNavigationRow(
                    "Attach images",
                    Icons.Default.Photo,
                    onAttachImage,
                    enabled = canAttachImage,
                    description = "Up to $MAX_CHAT_IMAGES_PER_MESSAGE images per message",
                )
                SettingsDivider()
                InspectionPreset(enabled = canRunSample, onClick = onRunSample)
            }
        }
    }
}

@Composable
private fun InspectionPreset(enabled: Boolean, onClick: () -> Unit) {
    SettingsNavigationRow(
        title = InspectionTask.TITLE,
        icon = Icons.Default.Description,
        onClick = onClick,
        enabled = enabled,
        description = "Sample task · runs without a model",
    )
}
