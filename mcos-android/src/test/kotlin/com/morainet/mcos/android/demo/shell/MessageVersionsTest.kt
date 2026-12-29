package com.morainet.mcos.android.demo.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageVersionsTest {
    private val prompt = ChatMessage(5, ChatRole.USER, "Summarize")
    private val answer = ChatMessage(6, ChatRole.AGENT, "Summary", useAsContext = true)

    @Test
    fun previewsAreBoundToTheFirstAnswerOfTheSelectedQuestion() {
        val next = prompt.copy(id = 8, text = "Later question")
        val edited = prompt.copy(id = 10, variantOf = prompt.id, text = "Edited")
        val task = SavedTask(
            id = "example",
            messages = listOf(prompt, answer, next),
            branches = listOf(
                MessageBranch(listOf(edited, ChatMessage(11, ChatRole.SYSTEM, "private error"),
                    next.copy(id = 12), answer.copy(id = 13, text = "Later answer")), null),
                MessageBranch(listOf(next.copy(id = 15, variantOf = next.id)), null),
            ),
        )
        assertEquals(
            mapOf(5L to VersionPreview("Summarize", "Summary"), 10L to VersionPreview("Edited", null)),
            task.versionPreviews(5),
        )
        assertTrue(task.versionPreviews(100).isEmpty())
    }

    @Test
    fun webAndImageRequestsKeepTheirOriginalMode() {
        val web = answer.copy(replyInfo = ReplyInfo(search = SearchTrace("Summarize")))
        val legacy = listOf(prompt, web).turnRequests(null)
        assertTrue(legacy.getValue(5).webRequest && legacy.getValue(6).webRequest)
        val images = listOf("img1", "img2")
        val rows = listOf(prompt.copy(imageIds = images), answer)
        assertEquals(images, rows.turnRequests(null).getValue(6).imageIds)
    }

    @Test
    fun previewsAndExecutionCardsAreNotReplayable() {
        assertTrue(listOf(prompt.copy(useAsContext = false), answer).turnRequests(null).isEmpty())
        for (kind in listOf(ChatMessageKind.PLAN, ChatMessageKind.RESULT)) {
            val card = answer.copy(kind = kind, useAsContext = false)
            assertTrue(listOf(prompt, card).turnRequests(null).isEmpty())
        }
    }

    @Test
    fun sameNameDoesNotPermitSendingAnOlderQuestionToAnotherDocument() {
        val rows = listOf(prompt.copy(documentName = "notes.txt"), answer)
        val file = ChatDocument("notes.txt", "Content", false, historyFromId = 5)
        assertEquals(2, rows.turnRequests(file).size)
        assertTrue(rows.turnRequests(null).isEmpty())
        assertTrue(rows.turnRequests(file.copy(historyFromId = 7)).isEmpty())
    }
}
