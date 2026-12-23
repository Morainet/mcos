package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.records.InspectionTask
import com.morainet.mcos.android.demo.shell.MAX_CHAT_IMAGES_PER_MESSAGE
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsNavigationRow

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
