package com.morainet.mcos.android.demo.chat

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.morainet.mcos.android.demo.shell.ChatDocument
import com.morainet.mcos.android.demo.shell.MAX_DOCUMENT_CHARS
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

private const val MAX_BYTES = 8 * 1024 * 1024

internal suspend fun readDocument(context: Context, uri: Uri): ChatDocument = withContext(Dispatchers.IO) {
    require(uri.scheme == "content")
    val resolver = context.contentResolver
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }?.substringAfterLast('/')?.filterNot { it.isISOControl() }?.takeLast(160) ?: error("Missing name")
    val data = requireNotNull(resolver.openInputStream(uri)).use { it.bounded(MAX_BYTES) }
    val format = name.substringAfterLast('.').lowercase()
    val text = when (format) {
        "pdf" -> {
            PDFBoxResourceLoader.init(context)
            PDDocument.load(data.inputStream(), MemoryUsageSetting.setupMainMemoryOnly(32L * 1024 * 1024)).use { pdf ->
                require(!pdf.isEncrypted && pdf.currentAccessPermission.canExtractContent())
                val stripper = PDFTextStripper()
                buildString {
                    for (page in 1..pdf.numberOfPages) {
                        stripper.startPage = page
                        stripper.endPage = page
                        val body = stripper.getText(pdf).trim()
                        if (body.isNotEmpty()) appendLine("[Page $page]\n$body")
                        if (length > MAX_DOCUMENT_CHARS) break
                    }
                }
            }
        }
        "docx", "xlsx" -> officeText(data, format)
        "txt", "md", "csv", "json", "tsv" -> data.decodeToString(throwOnInvalidSequence = true)
            .removePrefix("\uFEFF").also { require('\u0000' !in it) }
        else -> error("Unsupported document")
    }.trim()
    ChatDocument(name, text.take(MAX_DOCUMENT_CHARS), text.length > MAX_DOCUMENT_CHARS)
}

private fun InputStream.bounded(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        require(out.size() + n <= limit)
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

// No archive paths are written to disk. Bound *all* inflated entries, including discarded media.
internal fun officeText(data: ByteArray, format: String): String {
    val word = format == "docx"
    val sheet = Regex("""xl/worksheets/sheet(\d+)\.xml""")
    val parts = mutableMapOf<String, ByteArray>()
    ZipInputStream(data.inputStream()).use { zip ->
        var remaining = MAX_BYTES * 2
        var count = 0
        while (true) {
            val entry = zip.nextEntry ?: break
            require(++count <= 1024)
            val bytes = zip.bounded(remaining)
            remaining -= bytes.size
            val wanted = if (word) entry.name == "word/document.xml"
                else entry.name == "xl/sharedStrings.xml" || sheet.matches(entry.name)
            if (wanted) parts[entry.name] = bytes
        }
    }
    val shared = mutableListOf<String>()
    val output = StringBuilder()
    fun parse(xml: ByteArray, dictionary: Boolean = false) {
        val source = xml.decodeToString(throwOnInvalidSequence = true)
        require('\u0000' !in source && "<!DOCTYPE" !in source && "<!ENTITY" !in source)
        val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
        parser.parse(xml.inputStream(), object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): Nothing = error("External reference")
            var reading = false
            var kind = ""
            var position = ""
            val value = StringBuilder()
            override fun startElement(uri: String, local: String, qName: String, a: Attributes) {
                if (word) {
                    if (output.length > MAX_DOCUMENT_CHARS) return
                    if (local == "t") reading = true
                    if (local == "br" || local == "tab") output.append(' ')
                } else when (local) {
                    "si", "c" -> {
                        value.clear()
                        kind = a.getValue("t").orEmpty()
                        position = a.getValue("r").orEmpty().take(16)
                    }
                    "t", "v" -> reading = true
                }
            }
            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (!reading) return
                if (word) {
                    if (output.length <= MAX_DOCUMENT_CHARS) output.append(ch, start, length)
                } else {
                    require(value.length + length <= 100000)
                    value.append(ch, start, length)
                }
            }
            override fun endElement(uri: String, local: String, qName: String) {
                if (local == "v" || local == "t") reading = false
                if (dictionary && local == "si") {
                    require(shared.size < 100000)
                    shared.add(value.toString())
                }
                if (output.length > MAX_DOCUMENT_CHARS) return
                when {
                    word && local == "p" -> output.appendLine()
                    !word && local == "row" -> output.appendLine()
                    !word && local == "c" && value.isNotBlank() -> {
                        val cell = if (kind == "s") shared[value.toString().toInt()] else value.toString()
                        output.append(position).append('=').append(cell).append('\t')
                    }
                }
            }
        })
    }
    if (word) parse(parts.getValue("word/document.xml")) else {
        parts["xl/sharedStrings.xml"]?.let { parse(it, true) }
        for (path in parts.keys.filter(sheet::matches).sortedBy { sheet.matchEntire(it)!!.groupValues[1].toInt() }) {
            val start = output.length
            parse(parts.getValue(path))
            if (output.length > start) output.insert(start, "[" + path.substringAfterLast('/').removeSuffix(".xml") + "]\n")
            if (output.length > MAX_DOCUMENT_CHARS) break
        }
        require('=' in output)
    }
    return output.toString()
}
