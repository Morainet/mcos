package com.morainet.mcos.android.demo.chat

import androidx.lifecycle.viewModelScope
import com.morainet.mcos.android.demo.TestMarketplace
import com.morainet.mcos.android.demo.records.RecordExportPlugin
import com.morainet.mcos.android.demo.shell.McosViewModel
import com.morainet.mcos.android.demo.shell.ToolStatus
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StreamPreviewTest {
    @Test
    fun previewUsesOneRealReadAndKeepsSummaryOutOfModelHistory() = runBlocking {
        val main = UnconfinedTestDispatcher()
        Dispatchers.setMain(main)
        val folder = Files.createTempDirectory("stream-preview").toFile()
        val deps = TestMarketplace.deps(
            secureStore = TestMarketplace.FakeSecureStore(),
            plugins = listOf(RecordExportPlugin(folder)),
        )
        val vm = McosViewModel()
        try {
            vm.attach(deps)
            withTimeout(5000) { vm.uiState.first { it.tasksReady } }
            vm.previewStream("Example", requireNotNull(streamPreview)(true))
            withTimeout(5000) {
                while (vm.uiState.value.agentWorking) {
                    main.scheduler.advanceUntilIdle()
                    delay(10)
                }
            }
            val state = vm.uiState.value
            val read = state.transcript.flatMap { it.toolCalls }.single()
            assertEquals("record.latest_completed", read.commandId)
            assertEquals(ToolStatus.SUCCEEDED, read.status)
            assertTrue(state.transcript.none { it.useAsContext })
            val answer = state.transcript.last()
            val info = requireNotNull(answer.replyInfo)
            assertTrue(info.preview)
            assertEquals(1, info.observations)
            assertTrue(info.summary.contains("先查询"))
            assertTrue(answer.text.contains("**demo-002**"))
            assertFalse(answer.text.contains("先查询"))
            assertTrue(folder.listFiles().orEmpty().isEmpty())
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            deps.runtime.shutdown()
            folder.deleteRecursively()
            Dispatchers.resetMain()
        }
    }
}
