package com.morainet.mcos.android.demo.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.ReplyActivity
import com.morainet.mcos.android.demo.shell.ReplyInfo
import com.morainet.mcos.android.demo.shell.searchKeywords
import com.morainet.mcos.android.demo.shell.resultFields
import com.morainet.mcos.android.demo.shell.ToolCall
import com.morainet.mcos.android.demo.shell.ToolStatus
import kotlinx.coroutines.delay

/** A single disclosure survives planning, reads, streaming and completion. */
@Composable
internal fun ReplyHeader(
    id: Long,
    info: ReplyInfo,
    live: ReplyActivity?,
    slow: Boolean,
    calls: List<ToolCall>,
) {
    val colors = MaterialTheme.colorScheme
    val disclosure = rememberChatDisclosure(id)
    val expanded = disclosure.expanded
    val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(180), label = "Activity")
    val fields = remember(calls) { resultFields(calls) }
    val working = live != null || calls.any { it.status.active }
    val label = when {
        info.search != null -> when {
            live == null -> stringResource(R.string.web_done, info.search.sources.size)
            info.search.sources.isEmpty() -> stringResource(R.string.web_searching)
            info.firstTextMs == null -> stringResource(R.string.web_reading, info.search.sources.size)
            else -> stringResource(R.string.web_writing)
        }
        calls.any { it.status.active } -> toolHeadline(calls)
        live?.reading == true -> stringResource(R.string.reply_reading)
        live != null && info.firstTextMs != null -> stringResource(R.string.reply_writing)
        live != null && live.preparingTools > 0 -> stringResource(R.string.reply_preparing, live.preparingTools)
        live != null && info.observations > 0 -> stringResource(R.string.reply_synthesizing)
        live != null && slow -> stringResource(R.string.reply_slow)
        live != null && info.summary.isNotBlank() -> stringResource(R.string.reply_thinking)
        live != null -> stringResource(R.string.reply_compose)
        fields.isNotEmpty() && calls.all { it.status == ToolStatus.SUCCEEDED } ->
            stringResource(R.string.tool_fields, fields.size)
        calls.isNotEmpty() -> toolHeadline(calls)
        info.summary.isNotBlank() -> stringResource(R.string.reply_summary)
        else -> stringResource(R.string.chat_brand_name)
    }
    val toggle = stringResource(when {
        calls.isNotEmpty() -> if (expanded) R.string.tools_collapse else R.string.tools_expand
        else -> if (expanded) R.string.reply_hide else R.string.reply_show
    })
    val state = stringResource(if (expanded) R.string.tools_expanded else R.string.tools_collapsed)
    Column(Modifier.fillMaxWidth()) {
        Row(
            disclosure.header.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = toggle, onClick = disclosure.toggle)
                .semantics { stateDescription = state },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
        ) {
            if (working) {
                val spin = rememberInfiniteTransition(label = "Working").animateFloat(
                    0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "Halo",
                )
                HaloMark(Modifier.size(22.dp).graphicsLayer { rotationZ = spin.value })
            } else HaloMark(Modifier.size(22.dp))
            if (info.preview) {
                Text(stringResource(R.string.reply_preview), style = MaterialTheme.typography.labelMedium)
            }
            Crossfade(
                targetState = label, animationSpec = tween(140), label = "Reply phase",
                modifier = Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite },
            ) { phase ->
                Text(
                    phase, style = MaterialTheme.typography.titleSmall,
                    color = if (working) colors.primary else colors.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (live != null && fields.isEmpty() && calls.isNotEmpty() && !live.reading && calls.none { it.status.active }) {
                Text(
                    toolHeadline(calls), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            } else if (live != null && info.firstTextMs == null) WaitingTime(live)
            Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(17.dp).rotate(angle), tint = colors.onSurfaceVariant)
        }
        if (fields.isNotEmpty()) {
            ToolResultCard(fields)
        }
        AnimatedVisibility(
            visibleState = disclosure.visibility,
            enter = expandVertically(tween(210), expandFrom = Alignment.Top) + fadeIn(tween(165)),
            exit = shrinkVertically(tween(175), shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 10.dp, bottom = McosSpace.lg)
                    .drawBehind {
                        drawLine(colors.outlineVariant, Offset.Zero, Offset(0f, size.height), 1.5.dp.toPx())
                    }.padding(start = McosSpace.xl, top = McosSpace.xs, bottom = McosSpace.xs),
                verticalArrangement = Arrangement.spacedBy(McosSpace.lg),
            ) {
                info.search?.let { search ->
                    Text(stringResource(if (search.tavily) R.string.web_tavily else R.string.web_public),
                        style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    Text(if (search.tavily) search.query else searchKeywords(search.query), style = MaterialTheme.typography.bodyMedium)
                    search.sources.forEachIndexed { index, source ->
                        SourceRow(index + 1, source, compact = true)
                    }
                }
                if (info.summary.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(McosSpace.xs)) {
                        Text(stringResource(R.string.reply_summary), style = MaterialTheme.typography.titleSmall)
                        SelectionContainer {
                            Text(info.summary.trim(), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                calls.forEach { ToolStep(it) }
                val facts = listOfNotNull(
                    info.firstTextMs?.let { stringResource(R.string.reply_first_text, elapsed(it)) },
                    info.totalMs?.let { stringResource(R.string.reply_total, elapsed(it)) },
                )
                val detail = when {
                    facts.isNotEmpty() -> facts.joinToString("   ·   ")
                    info.search != null || live == null || calls.isNotEmpty() -> null
                    live.preparingTools > 0 -> stringResource(R.string.reply_pending_tools)
                    info.summary.isBlank() -> stringResource(R.string.reply_before_text)
                    else -> null
                }
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun WaitingTime(live: ReplyActivity) {
    var seconds by remember(live.id) { mutableLongStateOf(live.elapsedMs() / 1000) }
    LaunchedEffect(live.id) {
        while (true) {
            seconds = live.elapsedMs() / 1000
            delay(1000)
        }
    }
    if (seconds >= 3) {
        Text(
            stringResource(R.string.reply_elapsed, seconds),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun elapsed(ms: Long): String = when {
    ms == 0L -> stringResource(R.string.tools_sub_ms)
    ms < 1000 -> stringResource(R.string.tools_ms, ms)
    else -> stringResource(R.string.tools_seconds, ms / 1000.0)
}
