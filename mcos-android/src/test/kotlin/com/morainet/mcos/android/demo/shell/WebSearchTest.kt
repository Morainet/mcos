package com.morainet.mcos.android.demo.shell

import androidx.compose.ui.text.TextLinkStyles
import com.morainet.mcos.android.demo.TestMarketplace
import com.morainet.mcos.android.demo.chat.citedText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebSearchTest {
    @Test
    fun unavailableSearchIsDifferentFromEmptyAndOneServiceMayFail() = runBlocking {
        assertNull(searchWeb("q", null, false) { _, _, _, _ -> null })
        assertTrue(searchWeb("q", null, false) { _, _, _, _ -> emptyList() }!!.isEmpty())
        val source = searchSource("Title", "https://learn.microsoft.com/page",
            "Documentation index: https://learn.microsoft.com/llms.txt " +
                "如果需要访问由世纪互联运营的 Microsoft Azure 中国技术文档网站，请访问 https://docs.azure.cn。. 本文内容 useful")!!
        assertEquals("useful", source.snippet)
        assertEquals(listOf(source), searchWeb("q", null, false) { _, wiki, _, _ ->
            if (wiki == null) listOf(source) else null
        })
        var count = 0
        searchWeb("q", "test", false) { endpoint, _, key, question ->
            count++
            assertEquals("https://api.tavily.com/search", endpoint)
            assertEquals("test", key)
            assertEquals("q", question)
            emptyList()
        }
        assertEquals(1, count)
    }

    @Test
    fun onlyLinksFromResultsAreInteractive() {
        val text = citedText("A[2](https://fake.example) B[99] C[1]", 2, TextLinkStyles()) {}
        assertEquals("A [2] B C [1]", text.text)
        assertEquals(2, text.getLinkAnnotations(0, text.length).size)
    }

    @Test
    fun filtersUnsafeAndDuplicateUrls() {
        listOf("javascript:alert(1)", "http://example.com", "https://a@foo.com", "https://localhost",
            "https://127.0.0.1", "https://router.local").forEach { assertNull(searchSource("x", it, "y")) }
        val row = """{"title":"Title","description":"Summary","url":"https://example.com"}"""
        assertEquals(1, parseResults("""{"results":[$row,$row]}""").size)
        assertTrue(parseResults("""{"results":[]}""").isEmpty())
        assertEquals("Summary", parseResults("""{"results":[$row]}""".replace("description", "content"),
            tavily = true).single().snippet)
    }

    @Test
    fun savedSourceNumbersSurviveHistoryAndUrlsStayOutOfModelInput() = runBlocking {
        val results = parseResults("""{"query":{"search":[{"title":"A","pageid":12,"snippet":"a <b>test</b>"}]}}""", "zh")
        assertEquals("a test", results.single().snippet)
        val trace = SearchTrace("什么是 Azure Functions？", results)
        assertEquals("Azure Functions", searchKeywords(trace.query))
        assertFalse(trace.messages().last().content.contains("https://"))
        val message = ChatMessage(2, ChatRole.AGENT, "a [1]", replyInfo = ReplyInfo(totalMs = 100, search = trace))
        val store = TaskWorkspaceStore(TestMarketplace.FakeSecureStore())
        val task = SavedTask("a", messages = listOf(message))
        val workspace = TaskWorkspace("a", listOf(task))
        store.save(workspace)
        assertEquals(workspace, store.load())
    }
}
