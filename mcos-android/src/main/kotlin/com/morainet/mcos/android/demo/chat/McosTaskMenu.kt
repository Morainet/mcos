package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.LlmVendorUi
import com.morainet.mcos.android.demo.shell.MAX_CHAT_IMAGES_PER_MESSAGE
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsNavigationRow

@Composable
internal fun QuickTasksSheet(
    canRunSample: Boolean,
    canAttachImage: Boolean,
    onDismiss: () -> Unit,
    onAttachImage: () -> Unit,
    onRunSample: () -> Unit,
) {
    AgentSheet(stringResource(R.string.composer_quick_tasks), onDismiss) {
        SettingsGroup {
            SettingsNavigationRow(
                stringResource(R.string.chat_attach),
                Icons.Default.Photo,
                onAttachImage,
                enabled = canAttachImage,
                description = stringResource(R.string.chat_image_limit, MAX_CHAT_IMAGES_PER_MESSAGE),
            )
            SettingsDivider()
            SettingsNavigationRow(
                title = stringResource(R.string.workspace_inspection),
                icon = Icons.Default.Description,
                onClick = onRunSample,
                enabled = canRunSample,
                description = stringResource(R.string.workspace_inspection_detail),
            )
        }
    }
}

@Composable
internal fun ModelPickerSheet(
    vendors: List<LlmVendorUi>,
    currentId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onSettings: () -> Unit,
) {
    AgentSheet(stringResource(R.string.chat_models), onDismiss) {
        val available = vendors.filter { it.usable }
        SettingsGroup {
            available.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSelect(row.vendor.id) }.padding(McosSpace.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(row.model, style = MaterialTheme.typography.titleMedium)
                        Text(
                            row.vendor.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (row.vendor.id == currentId) {
                        Icon(Icons.Default.Check, stringResource(R.string.chat_selected),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                SettingsDivider()
            }
            SettingsNavigationRow(
                stringResource(R.string.model_settings_title), Icons.Default.Tune, onSettings,
                description = stringResource(R.string.model_settings_intro),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgentSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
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
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = McosSpace.xl, end = McosSpace.xl, bottom = McosSpace.xxl),
            verticalArrangement = Arrangement.spacedBy(McosSpace.lg),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
