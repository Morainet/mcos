package com.morainet.mcos.android.demo.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.shell.McosViewModel
import com.morainet.mcos.android.demo.ui.GroupedWorkspaceTheme
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup

@Composable
internal fun SettingsPage(
    vm: McosViewModel,
    ui: McosUiState,
    onBack: () -> Unit,
    onUseForChat: () -> Unit,
) {
    val row = ui.selectedVendor
    val id = row.vendor.id
    val health = ui.providerHealth.firstOrNull { it.providerId == id }
    var providersExpanded by rememberSaveable { mutableStateOf(false) }
    var modelsExpanded by remember(id) { mutableStateOf(false) }
    var advancedExpanded by rememberSaveable(id) { mutableStateOf(row.vendor.custom) }
    var revealKey by remember(id) { mutableStateOf(false) }
    val status = when {
        !row.usable -> R.string.model_settings_unconfigured
        ui.probing -> R.string.model_settings_testing
        health?.healthy == true -> R.string.model_settings_passed
        health?.healthy == false -> R.string.model_settings_failed
        else -> R.string.model_settings_not_tested
    }

    GroupedWorkspaceTheme {
        val palette = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize(), color = palette.background) {
            Box(contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 560.dp).fillMaxHeight().safeDrawingPadding()) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        TextButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(stringResource(R.string.workspace_conversations))
                        }
                        Text(
                            stringResource(R.string.model_settings_title),
                            Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() },
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.model_settings_intro),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceVariant,
                            )
                            Surface(shape = MaterialTheme.shapes.extraLarge, color = palette.surface) {
                                Text(
                                    stringResource(status),
                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.usable && !ui.probing && health?.healthy == false) palette.error
                                        else palette.onSurfaceVariant,
                                )
                            }
                        }

                        GroupLabel(stringResource(R.string.model_settings_connection))
                        SettingsGroup {
                            Box {
                                Surface(onClick = { providersExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    FormRow(stringResource(R.string.model_settings_provider)) {
                                        Text(
                                            row.vendor.name,
                                            Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        DisclosureIcon(expanded = true)
                                    }
                                }
                                DropdownMenu(
                                    expanded = providersExpanded,
                                    onDismissRequest = { providersExpanded = false },
                                ) {
                                    ui.vendors.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.vendor.name) },
                                            trailingIcon = if (option.vendor.id == id) {
                                                { Icon(Icons.Default.Check, contentDescription = null) }
                                            } else null,
                                            onClick = {
                                                providersExpanded = false
                                                if (option.vendor.id != id) vm.selectVendor(option.vendor.id)
                                            },
                                        )
                                    }
                                }
                            }
                            SettingsDivider(inset = 14.dp)
                            FormRow(stringResource(R.string.model_settings_model)) {
                                InlineField(
                                    label = stringResource(R.string.model_settings_model),
                                    value = row.model,
                                    hint = row.vendor.defaultModel.ifBlank {
                                        stringResource(R.string.model_settings_model)
                                    },
                                    onValueChange = { vm.onVendorModelChange(id, it) },
                                )
                                if (row.vendor.models.isNotEmpty()) {
                                    Box {
                                        IconButton(onClick = { modelsExpanded = true }, modifier = Modifier.size(48.dp)) {
                                            Icon(
                                                Icons.Default.KeyboardArrowDown,
                                                stringResource(R.string.model_settings_pick_model),
                                                tint = palette.primary,
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = modelsExpanded,
                                            onDismissRequest = { modelsExpanded = false },
                                        ) {
                                            row.vendor.models.forEach { model ->
                                                DropdownMenuItem(text = { Text(model) }, onClick = {
                                                    vm.onVendorModelChange(id, model)
                                                    modelsExpanded = false
                                                })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        GroupLabel(stringResource(R.string.model_settings_credentials), Modifier.padding(top = 14.dp))
                        SettingsGroup {
                            val keyLabel = stringResource(
                                if (row.vendor.keyOptional) R.string.model_settings_key_optional
                                else R.string.model_settings_key,
                            )
                            FormRow(keyLabel) {
                                InlineField(
                                    label = keyLabel,
                                    value = row.apiKey,
                                    hint = row.vendor.keyHint,
                                    onValueChange = { vm.onVendorKeyChange(id, it) },
                                    keyboardType = KeyboardType.Password,
                                    visualTransformation = if (revealKey) VisualTransformation.None
                                        else PasswordVisualTransformation(),
                                )
                                IconButton(onClick = { revealKey = !revealKey }, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        if (revealKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        stringResource(
                                            if (revealKey) R.string.model_settings_hide_key
                                            else R.string.model_settings_show_key,
                                        ),
                                        tint = palette.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.model_settings_direct),
                            Modifier.padding(start = 10.dp, top = 6.dp, bottom = 14.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceVariant,
                        )
                        SettingsGroup {
                            Surface(
                                onClick = { advancedExpanded = !advancedExpanded },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                FormRow(stringResource(R.string.model_settings_advanced)) {
                                    Box(Modifier.weight(1f))
                                    DisclosureIcon(advancedExpanded)
                                }
                            }
                            if (advancedExpanded) {
                                SettingsDivider(inset = 14.dp)
                                val label = stringResource(R.string.model_settings_endpoint)
                                FormRow(label) {
                                    InlineField(
                                        label = label,
                                        value = row.endpoint,
                                        hint = "https://…",
                                        onValueChange = { vm.onVendorEndpointChange(id, it) },
                                        keyboardType = KeyboardType.Uri,
                                    )
                                }
                            }
                        }
                        val note = when {
                            !row.usable -> stringResource(R.string.model_settings_required)
                            !ui.probing && health?.healthy == false ->
                                stringResource(R.string.model_settings_error, health.errorCode ?: "UNKNOWN")
                            else -> null
                        }
                        if (note != null) {
                            Text(
                                note,
                                Modifier.padding(start = 10.dp, top = 6.dp, bottom = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }
                    SettingsDivider(inset = 0.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = vm::refreshProbe,
                            enabled = row.usable && !ui.probing,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            if (ui.probing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.padding(end = 6.dp).size(14.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                            Text(stringResource(
                                if (ui.probing) R.string.model_settings_testing else R.string.model_settings_test,
                            ))
                        }
                        Button(
                            onClick = onUseForChat,
                            enabled = row.usable,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.model_settings_use))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(start = 10.dp, bottom = 5.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun FormRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 14.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(0.52f), style = MaterialTheme.typography.bodyMedium)
        content()
    }
}

@Composable
private fun DisclosureIcon(expanded: Boolean) {
    Icon(
        if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RowScope.InlineField(
    label: String,
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val palette = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyMedium
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = label },
        textStyle = textStyle.copy(color = palette.onSurface, textAlign = TextAlign.End),
        singleLine = true,
        cursorBrush = SolidColor(palette.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false),
        visualTransformation = visualTransformation,
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                if (value.isEmpty()) {
                    Text(hint, style = textStyle, color = palette.onSurfaceVariant, maxLines = 1)
                }
                inner()
            }
        },
    )
}
