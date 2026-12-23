package com.morainet.mcos.android.demo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.morainet.mcos.android.demo.LocalMcosDarkTheme

@Composable
internal fun GroupedWorkspaceTheme(content: @Composable () -> Unit) {
    val palette = MaterialTheme.colorScheme
    val colors = if (LocalMcosDarkTheme.current) {
        palette.copy(
            background = Color(0xFF191D25),
            surface = Color(0xFF252A34),
            surfaceVariant = Color(0xFF2E3541),
            outlineVariant = Color(0xFF3A4352),
        )
    } else {
        palette.copy(
            primary = Color(0xFF0958CA),
            background = Color(0xFFF2F2F7),
            surface = Color.White,
            surfaceVariant = Color(0xFFE8E8EF),
            outlineVariant = Color(0xFFDCDCE5),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
