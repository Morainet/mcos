package com.morainet.mcos.android.demo.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListBlock
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text as MarkdownText
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

private val markdownParser = Parser.builder().extensions(listOf(TablesExtension.create())).build()

@Composable
internal fun MarkdownReply(text: String, canCopyCode: Boolean, streaming: Boolean = false) {
    CompositionLocalProvider(LocalUriHandler provides rememberWebHandler()) {
        MarkdownContent(text, canCopyCode, streaming)
    }
}

@Composable
private fun MarkdownContent(text: String, canCopyCode: Boolean, streaming: Boolean) {
    if (!streaming) {
        MarkdownBlocks(remember(text) { markdownParser.parse(text) }, canCopyCode)
        return
    }
    // Parse complete snapshots off the UI thread and skip superseded ones during bursts.
    // The final message always renders the authoritative response without a trailing delay.
    val latest by rememberUpdatedState(text)
    val document by produceState<Node?>(initialValue = null) {
        snapshotFlow { latest }.conflate().collect { snapshot ->
            value = withContext(Dispatchers.Default) { markdownParser.parse(streamingMarkdown(snapshot)) }
            delay(32)
        }
    }
    document?.let { MarkdownBlocks(it, canCopyCode = false, streaming = true) }
}

@Composable
private fun MarkdownBlocks(parent: Node, canCopyCode: Boolean, streaming: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(McosSpace.lg)) {
        parent.children().forEach { block ->
            when (block) {
                is Paragraph -> InlineText(block, typing = streaming && block.next == null)
                is Heading -> {
                    val type = MaterialTheme.typography
                    val style = when (block.level) {
                        1 -> type.headlineSmall
                        2 -> type.titleLarge
                        else -> type.titleMedium
                    }
                    InlineText(block, style = style)
                }
                is ListBlock -> MarkdownList(block, canCopyCode)
                is BlockQuote -> Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(McosRadius.sm),
                ) {
                    Column(Modifier.fillMaxWidth().padding(McosSpace.lg)) { MarkdownBlocks(block, canCopyCode) }
                }
                is FencedCodeBlock -> CodeBlock(
                    code = block.literal,
                    canCopy = canCopyCode,
                    language = block.info.orEmpty().takeWhile { !it.isWhitespace() },
                )
                is IndentedCodeBlock -> CodeBlock(block.literal, canCopy = canCopyCode)
                is TableBlock -> MarkdownTable(block, streaming && block.next == null)
                is ThematicBreak -> HorizontalDivider()
                is HtmlBlock -> Text(block.literal.trimEnd(), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun MarkdownList(list: ListBlock, canCopyCode: Boolean) {
    val start = (list as? OrderedList)?.markerStartNumber
    Column(verticalArrangement = Arrangement.spacedBy(McosSpace.xs)) {
        list.children().forEachIndexed { index, item ->
            Row(horizontalArrangement = Arrangement.spacedBy(McosSpace.md)) {
                Text(if (start == null) "•" else "${start + index}.", style = MaterialTheme.typography.bodyLarge)
                Column(Modifier.weight(1f)) { MarkdownBlocks(item, canCopyCode) }
            }
        }
    }
}

@Composable
private fun CodeBlock(code: String, canCopy: Boolean, language: String = "") {
    val palette = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McosRadius.md),
        color = palette.surfaceVariant,
    ) {
        Column {
            if (code.isNotBlank() || language.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = McosSpace.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (language.isNotEmpty()) {
                            Text(
                                language,
                                color = palette.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (canCopy && code.isNotBlank()) CopyToClipboardButton(code, label = "Copy code")
                }
                HorizontalDivider(color = palette.outlineVariant)
            }
            Text(
                code.trimEnd('\n'),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(McosSpace.lg),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun MarkdownTable(table: TableBlock, streaming: Boolean) {
    val palette = MaterialTheme.colorScheme
    val columns = table.firstChild?.firstChild?.children()?.count()?.coerceAtLeast(1) ?: 1
    Surface(
        shape = RoundedCornerShape(McosRadius.md),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.outlineVariant.copy(alpha = .65f)),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = (maxWidth / columns).coerceAtLeast(116.dp)
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                table.children().forEach { section ->
                    val header = section == table.firstChild
                    section.children().forEach { row ->
                        if (!header) HorizontalDivider(color = palette.outlineVariant.copy(alpha = .55f))
                        Row(Modifier.background(if (header) palette.surfaceVariant else Color.Transparent)) {
                            val writingRow = streaming && !header && section.next == null && row.next == null
                            val activeCell = if (writingRow) row.children().lastOrNull { it.firstChild != null } else null
                            row.children().forEach { cell ->
                                InlineText(
                                    cell, typing = cell === activeCell,
                                    style = if (header) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.width(width).padding(horizontal = McosSpace.lg, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineText(
    node: Node,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    typing: Boolean = false,
) {
    val palette = MaterialTheme.colorScheme
    val text = remember(node, palette.primary, palette.surfaceVariant) {
        buildAnnotatedString { appendInline(node, palette.primary, palette.surfaceVariant) }
    }
    if (!typing) {
        Text(text, modifier = modifier, style = style)
        return
    }
    // Draw outside the text buffer so the cursor never wraps a line or enters a selection.
    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val pulse = rememberInfiniteTransition(label = "Writing").animateFloat(
        .3f, 1f, infiniteRepeatable(tween(560), RepeatMode.Reverse), label = "Cursor opacity",
    )
    Text(
        text, style = style,
        onTextLayout = { layout.value = it },
        modifier = modifier.fillMaxWidth().drawWithContent {
            drawContent()
            val result = layout.value ?: return@drawWithContent
            val end = result.getCursorRect(result.layoutInput.text.length)
            val x = end.right + 6.dp.toPx()
            if (x + 3.dp.toPx() < size.width && end.right >= result.getLineRight(result.lineCount - 1) - 1f) {
                drawCircle(palette.primary, 3.dp.toPx(), Offset(x, end.center.y), alpha = pulse.value)
            }
        },
    )
}

private fun AnnotatedString.Builder.appendInline(node: Node, linkColor: Color, codeBackground: Color) {
    when (node) {
        is MarkdownText -> append(node.literal)
        is SoftLineBreak, is HardLineBreak -> append('\n')
        is Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) {
            append(node.literal)
        }
        is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            node.children().forEach { appendInline(it, linkColor, codeBackground) }
        }
        is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
            node.children().forEach { appendInline(it, linkColor, codeBackground) }
        }
        is Link -> {
            val url = runCatching { URI(node.destination) }.getOrNull()
            if (url?.host != null && url.userInfo == null && url.scheme?.lowercase() in setOf("https", "http")) {
                val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Url(node.destination, styles)) {
                    node.children().forEach { appendInline(it, linkColor, codeBackground) }
                }
            } else {
                node.children().forEach { appendInline(it, linkColor, codeBackground) }
            }
        }
        is HtmlInline -> append(node.literal)
        else -> node.children().forEach { appendInline(it, linkColor, codeBackground) }
    }
}

private fun Node.children(): Sequence<Node> = generateSequence(firstChild) { it.next }
