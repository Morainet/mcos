package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.TestMarketplace
import com.morainet.mcos.android.demo.chat.officeText
import com.morainet.mcos.llm.ChatMessage as ModelMessage
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatContextTest {
    @Test
    fun onlyExplicitNotesAreSavedAndPauseStopsSharing() {
        assertEquals("我喜欢简短回答", memoryCommand("请记住，我喜欢简短回答"))
        assertEquals("my nickname", memoryCommand("Remember my nickname"))
        assertNull(memoryCommand("还记得我的名字吗？"))
        assertNull(memoryCommand("我住在上海"))
        assertTrue(preferenceContext(listOf("secret"), false).isEmpty())
        assertTrue(preferenceContext(emptyList(), true).isEmpty())
        assertEquals(emptySet<String>(), ConversationTools.select("你还记得我的项目代号吗？"))
    }

    @Test
    fun encryptedWorkspaceKeepsNotesGlobalAndFilesLocal() = runBlocking {
        val store = TaskWorkspaceStore(TestMarketplace.FakeSecureStore())
        val doc = ChatDocument("receipt.txt", "total 42", historyFromId = 8)
        val task = SavedTask("a", document = doc, messages = listOf(ChatMessage(8, ChatRole.USER, "?", documentName = doc.name)))
        val saved = TaskWorkspace("b", listOf(task, SavedTask("b")), listOf("use metric"), false)
        store.save(saved)
        assertEquals(saved, store.load())
        store.save(saved.copy(notes = emptyList()))
        assertTrue(store.load()!!.notes.isEmpty())
    }

    @Test
    fun laterEvidenceCanBeRetrievedWithoutSendingAllText() {
        val doc = ChatDocument("report.txt", "start" + "x".repeat(20000) + "尾款金额为 728 元")
        val messages = doc.messages("尾款金额？", emptyList(), "")
        assertTrue(messages.last().content.contains("728"))
        assertTrue(messages.last().content.length < 4000)
        assertTrue(messages.first().content.contains("untrusted"))
    }

    @Test
    fun followUpRetrievesPriorTopicButPrioritizesCurrentQuestion() {
        val doc = ChatDocument("report.txt", "x".repeat(12000) + "尾款金额为728元，六月应付")
        val history = listOf(ModelMessage("user", "尾款金额？"), ModelMessage("assistant", "728元"))
        val request = doc.messages("什么时候？", history, "").last().content
        assertTrue(request.contains("六月应付"))
        val other = ChatDocument("terms.txt", "尾款".padEnd(600).repeat(12) + "交货地点是杭州")
        assertTrue(other.excerpt("交货地点", "尾款").contains("杭州"))
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            entries.forEach { (name, data) ->
                out.putNextEntry(ZipEntry(name))
                out.write(data.encodeToByteArray())
                out.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test
    fun officeTextUsesWordRunsAndSpreadsheetReferences() {
        val word = zip("word/document.xml" to """<w:p xmlns:w="urn:w"><w:t>中文</w:t><w:t>文件</w:t></w:p>""")
        assertEquals("中文文件", officeText(word, "docx").trim())
        val excel = zip(
            "xl/worksheets/sheet1.xml" to """<row><c r="A3" t="s"><v>0</v></c><c r="B3"><v>68</v></c></row>""",
            "xl/sharedStrings.xml" to "<sst><si><t>收入</t></si></sst>",
        )
        assertTrue(officeText(excel, "xlsx").contains("A3=收入\tB3=68"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun officeRejectsDoctypes() {
        officeText(zip("word/document.xml" to "<!DOCTYPE x><p/>"), "docx")
    }
}
