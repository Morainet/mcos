package com.morainet.mcos.android.demo.chat

import com.morainet.mcos.android.demo.shell.ChatDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentBodyTest {
    private val sheet = ChatDocument("Sales.xlsx", "[sheet1]\nA1=城市\tB1=数量\t\nA2=杭州\tB2=168")
    @Test fun rendersContiguousRows() {
        assertEquals(listOf(listOf("城市", "数量"), listOf("杭州", "168")), spreadsheetRows(sheet))
    }
    @Test fun ambiguousDataKeepsOriginalCoordinates() {
        assertNull(spreadsheetRows(sheet.copy(text = sheet.text.replace("B2", "C2"))))
        assertNull(spreadsheetRows(sheet.copy(text = sheet.text + "\n[sheet2]\nA1=上海")))
        assertNull(spreadsheetRows(sheet.copy(truncated = true)))
        assertNull(spreadsheetRows(sheet.copy(name = "notes.txt")))
    }
}
