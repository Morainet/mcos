package com.morainet.mcos.android.demo.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceNavigationTest {
    @Test
    fun openingDrawerKeepsChatMounted() {
        assertEquals(ShellPage.AGENT, ShellPage.MENU.content)
        assertEquals(ShellPage.AGENT, ShellPage.MENU.parent())
        ShellPage.entries.filterNot { it == ShellPage.MENU }.forEach { assertEquals(it, it.content) }
    }

    @Test
    fun modelSettingsReturnToTheirEntryPoint() {
        assertEquals(ShellPage.AGENT, ShellPage.MODEL_SETUP.parent())
        assertEquals(ShellPage.MENU, ShellPage.SETTINGS.parent())
    }

    @Test
    fun bothSearchEntrancesUseFullScreenSearchAndReturnToTheirOrigin() {
        assertEquals(true, ShellPage.HOME_SEARCH.isSearch)
        assertEquals(true, ShellPage.SEARCH.isSearch)
        assertEquals(ShellPage.AGENT, ShellPage.HOME_SEARCH.parent())
        assertEquals(ShellPage.MENU, ShellPage.SEARCH.parent())
    }

    @Test
    fun historyAndSearchReturnToDrawerAndNestedToolsReturnToCapabilities() {
        listOf(ShellPage.HISTORY, ShellPage.SEARCH, ShellPage.TOOLS).forEach {
            assertEquals(ShellPage.MENU, it.parent())
        }
        listOf(ShellPage.SKILLS, ShellPage.MCP).forEach {
            assertEquals(ShellPage.TOOLS, it.parent())
        }
    }
}
