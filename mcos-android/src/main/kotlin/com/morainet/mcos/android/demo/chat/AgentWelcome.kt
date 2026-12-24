package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AgentWelcome(
    availableHeight: Dp,
    showPrompts: Boolean,
    onPrompt: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val small = availableHeight < 400.dp
    val haloSize = if (small) 60.dp else 84.dp
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .heightIn(min = availableHeight).padding(vertical = McosSpace.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HaloMark(
            Modifier.size(haloSize).drawWithCache {
                // Keep the glow within the viewport, including while the keyboard is resizing it.
                val radius = minOf(size.width * 1.65f, availableHeight.toPx() * .32f)
                val left = size.center - Offset(size.width * .42f, 0f)
                val right = size.center + Offset(size.width * .42f, 0f)
                val blue = Brush.radialGradient(listOf(Color(0x263AABFF), Color(0x003AABFF)), left, radius)
                val lilac = Brush.radialGradient(listOf(Color(0x26816AFF), Color(0x00816AFF)), right, radius)
                onDrawBehind {
                    drawCircle(blue, radius, left)
                    drawCircle(lilac, radius, right)
                }
            },
        )
        Text(
            stringResource(R.string.chat_welcome),
            Modifier.padding(top = if (small) McosSpace.lg else McosSpace.xxl),
            style = if (small) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (showPrompts) {
            FlowRow(
                modifier = Modifier.widthIn(max = 380.dp).padding(top = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                maxItemsInEachRow = 2,
            ) {
                PromptChip(Icons.AutoMirrored.Outlined.Notes, colors.primary,
                    R.string.prompt_notes, R.string.draft_notes, onPrompt)
                PromptChip(Icons.Outlined.Lightbulb, colors.tertiary,
                    R.string.prompt_ideas, R.string.draft_ideas, onPrompt)
                PromptChip(Icons.Outlined.Create, colors.secondary,
                    R.string.prompt_write, R.string.draft_write, onPrompt)
                PromptChip(Icons.Outlined.CalendarToday, colors.primary,
                    R.string.prompt_plan, R.string.draft_plan, onPrompt)
            }
        }
    }
}

@Composable
private fun PromptChip(icon: ImageVector, tint: Color, label: Int, draft: Int, onPrompt: (String) -> Unit) {
    val text = stringResource(draft)
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { onPrompt(text) },
        shape = CircleShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier.heightIn(min = 42.dp).padding(horizontal = McosSpace.xl, vertical = McosSpace.md),
            horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = tint)
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// The launcher artwork has an opaque black matte. Use its RGB intensity as coverage on any surface.
private val HaloFilter = ColorFilter.colorMatrix(
    ColorMatrix(floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0.1f, 0.25f, 1.2f, 0f, 0f,
    )),
)

@Composable
internal fun HaloMark(modifier: Modifier) {
    Image(
        painterResource(R.drawable.mcos_halo),
        contentDescription = null,
        modifier = modifier.scale(1.45f),
        colorFilter = HaloFilter,
    )
}
