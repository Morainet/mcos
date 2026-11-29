package com.morainet.mcos.android.demo.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.shell.LlmVendorUi
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.shell.McosViewModel
import com.morainet.mcos.android.demo.ui.PageHeader
import com.morainet.mcos.android.demo.ui.QuietField
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.StatusDot

@Composable
internal fun SettingsPage(
    vm: McosViewModel,
    ui: McosUiState,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PageHeader(
            title = "API Providers",
            description = "Pick the vendor chat uses; each keeps its own key, model and endpoint on-device.",
        )
        SettingsGroup {
            Column(Modifier.selectableGroup()) {
                ui.vendors.forEachIndexed { index, row ->
                    val health = ui.providerHealth.firstOrNull { it.providerId == row.vendor.id }
                    VendorRow(
                        row = row,
                        selected = ui.selectedVendorId == row.vendor.id,
                        probing = ui.probing,
                        healthy = health?.healthy,
                        healthError = health?.errorCode,
                        onSelect = { vm.selectVendor(row.vendor.id) },
                        onKeyChange = { vm.onVendorKeyChange(row.vendor.id, it) },
                        onModelChange = { vm.onVendorModelChange(row.vendor.id, it) },
                        onEndpointChange = { vm.onVendorEndpointChange(row.vendor.id, it) },
                        onProbe = { vm.refreshProbe() },
                    )
                    if (index < ui.vendors.lastIndex) SettingsDivider(inset = McosSpace.xl)
                }
            }
        }
        Spacer(Modifier.height(McosSpace.xl))
    }
}

@Composable
private fun VendorRow(
    row: LlmVendorUi,
    selected: Boolean,
    probing: Boolean,
    healthy: Boolean?,
    healthError: String?,
    onSelect: () -> Unit,
    onKeyChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onEndpointChange: (String) -> Unit,
    onProbe: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(selected && row.apiKey.isBlank()) }
    var revealKey by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().animateContentSize().padding(horizontal = McosSpace.xl, vertical = McosSpace.xs)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                    .padding(vertical = McosSpace.md),
                horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Spacer(Modifier.width(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(row.vendor.name, style = MaterialTheme.typography.bodyLarge, color = palette.onSurface)
                    val (dot, statusText) = when {
                        healthy == true -> palette.primary to "ready · ${row.model}"
                        healthy == false -> palette.error to "down · ${healthError ?: "probe failed"}"
                        row.apiKey.isNotBlank() || row.vendor.keyOptional ->
                            palette.secondary to "configured · ${row.model}"
                        else -> palette.onSurfaceVariant to "no key"
                    }
                    StatusDot(color = dot, text = statusText)
                }
            }
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide" else "Edit")
            }
        }

        if (expanded) {
            Spacer(Modifier.height(McosSpace.lg))
            FieldLabel("API key" + if (row.vendor.keyOptional) " · optional" else "")
            QuietField(
                value = row.apiKey,
                onValueChange = onKeyChange,
                placeholder = row.vendor.keyHint,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    IconButton(onClick = { revealKey = !revealKey }) {
                        Icon(
                            if (revealKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (revealKey) "Hide key" else "Show key",
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )
            Spacer(Modifier.height(McosSpace.md))
            FieldLabel("Model")
            QuietField(
                value = row.model,
                onValueChange = onModelChange,
                placeholder = row.vendor.defaultModel.ifBlank { "model name" },
                modifier = Modifier.fillMaxWidth(),
            )
            if (row.vendor.models.isNotEmpty()) {
                Spacer(Modifier.height(McosSpace.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(McosSpace.sm)) {
                    row.vendor.models.forEach { m ->
                        FilterChip(
                            selected = row.model == m,
                            onClick = { onModelChange(m) },
                            label = {
                                Text(m, style = MaterialTheme.typography.labelSmall)
                            },
                            shape = RoundedCornerShape(McosRadius.pill),
                            border = BorderStroke(1.dp, palette.outline),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.surface,
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = palette.onPrimary,
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(McosSpace.md))
            FieldLabel("Endpoint")
            QuietField(
                value = row.endpoint,
                onValueChange = onEndpointChange,
                placeholder = "https://…/v1/chat/completions",
                modifier = Modifier.fillMaxWidth(),
                mono = true,
            )
            Spacer(Modifier.height(McosSpace.lg))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onProbe,
                    enabled = !probing && row.usable,
                    shape = RoundedCornerShape(McosRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                ) {
                    if (probing) {
                        CircularProgressIndicator(
                            Modifier.size(14.dp), strokeWidth = 2.dp,
                            color = palette.onPrimary,
                        )
                        Spacer(Modifier.width(McosSpace.sm))
                        Text("Testing…")
                    } else {
                        Icon(
                            Icons.Default.CheckCircle, contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(McosSpace.xs))
                        Text("Test")
                    }
                }
                Spacer(Modifier.width(McosSpace.lg))
                if (!row.usable) {
                    Text(
                        if (row.vendor.custom) "enter endpoint + model + key" else "enter an API key",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = McosSpace.sm, start = McosSpace.xs),
    )
}
