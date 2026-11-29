package com.morainet.mcos.android.demo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace

/** Rounded tinted square holding one icon — the page/card identity mark. */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    size: Int = 40,
    iconSize: Int = 21,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(size.dp)
            .background(tint.copy(alpha = 0.12f), RoundedCornerShape(McosRadius.md)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize.dp))
    }
}

@Composable
internal fun NavigationButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val palette = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = palette.surface,
        contentColor = if (enabled) palette.primary else palette.outline,
        border = BorderStroke(1.dp, palette.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun PageHeader(title: String, description: String? = null) {
    Column(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = McosSpace.lg, bottom = McosSpace.xl),
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        if (description != null) {
            Spacer(Modifier.height(McosSpace.xs))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McosRadius.lg),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(content = content)
    }
}

@Composable
internal fun SettingsDivider(inset: Dp = 56.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = inset),
        thickness = Dp.Hairline,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
internal fun SettingsNavigationRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    description: String? = null,
) {
    val palette = MaterialTheme.colorScheme
    val foreground = if (enabled) palette.onSurface else palette.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, if (enabled) palette.primary else foreground, size = 30, iconSize = 16)
        Column(Modifier.weight(1f)) {
            Text(title, color = foreground, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.outline,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Section label inside a page ("ADD SERVER", "IMPORT" …). */
@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 1.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = McosSpace.md),
    )
}

/**
 * Quiet filled field — surfaceAlt fill, no border (the composer's treatment).
 * Secondary pages use this instead of outlined fields so the whole shell
 * shares one input language.
 */
@Composable
fun QuietField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    mono: Boolean = false,
    minLinesHeight: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions =
        androidx.compose.foundation.text.KeyboardActions.Default,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null,
) {
    val palette = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.let {
            if (minLinesHeight != null) it.heightIn(min = minLinesHeight.dp) else it
        },
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.sp,
            fontFamily = if (mono) androidx.compose.ui.text.font.FontFamily.Monospace else null,
        ),
        placeholder = {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = palette.onSurfaceVariant),
            )
        },
        shape = RoundedCornerShape(McosRadius.md),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        trailingIcon = trailing,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = palette.surfaceVariant,
            unfocusedContainerColor = palette.surfaceVariant,
            cursorColor = palette.primary,
        ),
    )
}


/** Small status dot + text pair (connection state etc.). */
@Composable
fun StatusDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(color, androidx.compose.foundation.shape.CircleShape))
        Spacer(Modifier.width(McosSpace.md))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
