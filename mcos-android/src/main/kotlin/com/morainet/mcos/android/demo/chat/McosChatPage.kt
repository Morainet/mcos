package com.morainet.mcos.android.demo.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.control.PhoneCommand
import com.morainet.mcos.android.demo.shell.AgentProgress
import com.morainet.mcos.android.demo.shell.ChatMessage
import com.morainet.mcos.android.demo.shell.ChatRole
import com.morainet.mcos.android.demo.shell.MAX_CHAT_IMAGES_PER_MESSAGE
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.shell.McosViewModel
import com.morainet.mcos.android.demo.shell.memoryCommand
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarButton

@Composable
internal fun AgentPage(
    vm: McosViewModel,
    ui: McosUiState,
    canSwitch: Boolean,
    imageStore: ChatImageStore,
    onOpenImages: (List<String>, Int) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onConnectModel: () -> Unit,
    onRunSample: () -> Unit,
    onScreen: () -> Unit,
) {
    val window = LocalWindowInfo.current
    val focused = window.isWindowFocused
    LaunchedEffect(focused, ui.tasksReady, ui.selectedVendor, ui.nlText.isNotBlank()) {
        if (focused && ui.tasksReady) vm.prepareLocalModel()
    }
    val canStart = canSwitch && ui.taskResumeAtMs == null
    var editing by remember(ui.activeTaskId) { mutableStateOf<ChatMessage?>(null) }
    var editText by remember(ui.activeTaskId) { mutableStateOf("") }
    var web by rememberSaveable(ui.activeTaskId) { mutableStateOf(false) }
    var webSettings by remember { mutableStateOf(false) }
    val canRun = (!web || ui.nlText.trim().length in 1..300) && canStart && (ui.nlText.isNotBlank() || ui.draftImageIds.isNotEmpty() || ui.document != null)
    val context = LocalContext.current.applicationContext
    val documentQuestion = stringResource(R.string.doc_default)
    var memories by remember { mutableStateOf(false) }
    var pendingNote by remember { mutableStateOf<String?>(null) }
    var documentTask by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val task = documentTask
        documentTask = null
        if (uri != null && task != null) {
            vm.attachDocument(task, context.getString(R.string.doc_invalid)) { readDocument(context, uri) }
        }
    }
    val remainingImageSlots = MAX_CHAT_IMAGES_PER_MESSAGE - ui.draftImageIds.size
    val showingToolProgress = ui.agentWorking && ui.transcript.any { message ->
        message.toolCalls.any { it.status.active }
    }
    val activity = ui.replyActivity
    val liveMessage = ui.streamingReply ?: activity?.let { ChatMessage(it.id, ChatRole.AGENT, "") }
    val progress = ui.agentProgress?.labelRes?.takeUnless {
        showingToolProgress || liveMessage != null
    }?.let { stringResource(it) }
    var quickTasksOpen by rememberSaveable { mutableStateOf(false) }
    var imagePickerTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ChatImagesPicker) { uris ->
        val taskId = imagePickerTaskId
        imagePickerTaskId = null
        if (taskId != null) vm.prepareChatImages(taskId, uris, imageStore::import)
    }
    val takePhoto = rememberCameraCapture { taskId, uri ->
        vm.prepareChatImages(taskId, listOf(uri), imageStore::import)?.also { web = false }
    }
    val focus = LocalFocusManager.current
    val editor = remember { FocusRequester() }
    var editorAttached by remember { mutableStateOf(false) }
    val question = editing
    val cancelEdit = {
        focus.clearFocus()
        editing = null
        editText = ""
    }
    BackHandler(enabled = question != null, onBack = cancelEdit)
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(question?.id) {
        if (question != null) {
            // The message popup owns window focus until it has been dismissed.
            snapshotFlow { window.isWindowFocused }.first { it }
            editor.requestFocus()
            withFrameNanos { }
            keyboard?.show()
        }
    }
    val resend: (Long, String?) -> Unit = { id, text ->
        focus.clearFocus()
        if (ui.selectedVendor.usable) {
            vm.resend(id, text, context.getString(R.string.web_empty), context.getString(R.string.web_error))
            cancelEdit()
        } else onConnectModel()
    }
    var modelPickerOpen by rememberSaveable { mutableStateOf(false) }
    val canChooseModel = canStart && !ui.agentWorking
    val openImagePreview: (List<String>, Int) -> Unit = { ids, index ->
        focus.clearFocus()
        onOpenImages(ids, index)
    }
    var showControls by remember(ui.activeTaskId) { mutableStateOf(false) }
    var pendingControl by remember(ui.activeTaskId, ui.nlText) { mutableStateOf<PhoneCommand?>(null) }
    if (showControls) {
        PhoneControlMenu({ showControls = false }) { example ->
            showControls = false
            web = false
            vm.onNlTextChange(example)
        }
    }
    pendingControl?.let { command ->
        PhoneConfirmation(command, ui.nlText, { pendingControl = null }) {
            pendingControl = null
            vm.confirmPhoneCommand(context, ui.activeTaskId, ui.nlText, command)
        }
    }
    val submit: () -> Unit = {
        if (canRun) {
            focus.clearFocus()
            val note = if (ui.document == null && ui.draftImageIds.isEmpty()) memoryCommand(ui.nlText) else null
            val control = if (!web && ui.document == null && ui.draftImageIds.isEmpty()) {
                PhoneCommand.parse(ui.nlText)
            } else null
            when {
                control == PhoneCommand.InvalidLevel || (control != null && !ui.selectedVendor.usable) -> pendingControl = control
                note != null -> pendingNote = note
                ui.selectedVendor.usable -> {
                    vm.agentTurn(documentQuestion, web, context.getString(R.string.web_empty), context.getString(R.string.web_error))
                    web = false
                }
                else -> onConnectModel()
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 240.dp
        val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            if (!compact || !keyboardVisible) {
                ChatHeader(
                    model = ui.selectedVendor.takeIf { it.usable }?.model,
                    canChooseModel = canChooseModel,
                    onChooseModel = {
                        focus.clearFocus()
                        modelPickerOpen = true
                    },
                    canCreate = canSwitch &&
                        (ui.document != null || ui.transcript.isNotEmpty() || ui.nlText.isNotBlank() || ui.draftImageIds.isNotEmpty()),
                    onOpenSearch = {
                        focus.clearFocus()
                        onOpenSearch()
                    },
                    onOpenMenu = {
                        focus.clearFocus()
                        onOpenMenu()
                    },
                    onNewTask = {
                        focus.clearFocus()
                        vm.newTask()
                    },
                )
            }
            ui.taskHistoryError?.let { message ->
                Text(
                    message,
                    modifier = Modifier.padding(McosSpace.sm),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val feed = Modifier.fillMaxWidth().weight(1f)
            if (ui.transcript.isEmpty()) {
                BoxWithConstraints(feed, contentAlignment = Alignment.Center) {
                    if (maxHeight >= 144.dp) {
                        AgentWelcome(
                            availableHeight = maxHeight,
                            showPrompts = editorAttached && !keyboardVisible && ui.nlText.isEmpty() &&
                                ui.draftImageIds.isEmpty() && ui.document == null && canStart,
                            onPrompt = {
                                if (editorAttached) {
                                    vm.onNlTextChange(it)
                                    editor.requestFocus()
                                }
                            },
                        )
                    }
                }
            } else {
                key(ui.activeTaskId) {
                    TaskConversation(
                        messages = ui.transcript + listOfNotNull(liveMessage),
                        activity = activity,
                        slow = ui.agentProgress == AgentProgress.SLOW_MODEL_RESPONSE,
                        canRestoreRequest = canStart && ui.nlText.isEmpty() && ui.draftImageIds.isEmpty(),
                        onRestoreRequest = vm::restoreRequestForEditing,
                        versions = ui.messageVersions,
                        document = ui.document,
                        canRevise = canStart && !ui.agentWorking && question == null,
                        onVersion = vm::changeVersion,
                        previews = vm::versionPreviews,
                        onEdit = { editing = it; editText = it.text },
                        onRegenerate = { resend(it, null) },
                        imageStore = imageStore,
                        onOpenImages = openImagePreview,
                        modifier = feed,
                    )
                }
            }
            if (progress != null) {
                TaskProgress(progress, spinning = ui.agentProgress != AgentProgress.AWAITING_APPROVAL)
            } else if (!ui.agentWorking && ui.taskResumeAtMs != null) {
                TaskProgress(stringResource(R.string.chat_waiting), spinning = false)
            }
            Box(Modifier.fillMaxWidth()) {
                if (question != null) {
                    val valid = canStart && editText.isNotBlank() && editText.trim() != question.text.trim() &&
                        (!question.webRequest || editText.trim().length <= 300)
                    TaskComposer(
                        taskId = "edit-${question.id}",
                        text = editText,
                        enabled = canStart,
                        canRun = valid,
                        running = false,
                        compact = compact,
                        editor = editor,
                        attachment = {
                            EditHeading(question, editText.trim().length, cancelEdit)
                        },
                        onOpenQuickTasks = null,
                        onTextChange = { editText = it },
                        onRun = { if (valid) resend(question.id, editText.trim()) },
                        onStop = {},
                    )
                } else TaskComposer(
                    taskId = ui.activeTaskId,
                    onEditorAttached = { editorAttached = it },
                    text = ui.nlText,
                    enabled = ui.tasksReady,
                    canRun = canRun,
                    running = ui.agentWorking,
                    compact = compact,
                    editor = editor,
                    attachment = {
                        if (web) WebChip(ui.tavily, ui.nlText.trim().length, { webSettings = true }, { web = false })
                        ui.document?.let {
                            DocumentChip(it, canSwitch, vm::removeDocument,
                                suggest = if (editorAttached && canStart && ui.nlText.isBlank()) vm::onNlTextChange else null)
                        }
                        if (ui.preparingDocument) {
                            Text(stringResource(R.string.doc_progress), Modifier.padding(McosSpace.md))
                        }
                        DraftImageStrip(
                            imageIds = ui.draftImageIds,
                            imageStore = imageStore,
                            compact = compact,
                            enabled = canSwitch,
                            onRemove = vm::removeChatImage,
                            onOpen = { openImagePreview(ui.draftImageIds, it) },
                        )
                        if (!compact && editorAttached && canStart && ui.nlText.isEmpty() &&
                            (ui.document != null || ui.draftImageIds.isNotEmpty())
                        ) {
                            AttachmentSuggestions(ui.document != null, vm::onNlTextChange)
                        }
                        val status = if (ui.preparingImage) stringResource(R.string.chat_preparing) else ui.imageError
                        if (status != null) {
                            Text(
                                status,
                                modifier = Modifier.padding(McosSpace.sm),
                                color = if (ui.imageError == null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                    onOpenQuickTasks = {
                        focus.clearFocus()
                        quickTasksOpen = true
                    },
                    onTextChange = vm::onNlTextChange,
                    onRun = submit,
                    onStop = vm::cancelAgentTurn,
                )
                if (quickTasksOpen) {
                    val goal = stringResource(R.string.reply_preview_goal)
                    val chinese = LocalConfiguration.current.locales[0].language == "zh"
                    QuickTaskMenu(
                        onStreamPreview = streamPreview?.let { create ->
                            {
                                quickTasksOpen = false
                                vm.previewStream(goal, create(chinese))
                            }
                        },
                        canRunSample = canStart,
                        documentName = ui.document?.name,
                        onRemoveDocument = { vm.removeDocument() },
                        canSearch = canStart && ui.draftImageIds.isEmpty(),
                        onSearch = { quickTasksOpen = false; web = true },
                        canAttachImage = canStart && remainingImageSlots > 0 && ui.document == null,
                        canAttachDocument = canStart && ui.draftImageIds.isEmpty() && ui.document == null,
                        onMemory = { quickTasksOpen = false; memories = true },
                        onDocument = {
                            quickTasksOpen = false
                            web = false
                            documentTask = ui.activeTaskId
                            picker.launch(arrayOf(
                                "application/pdf", "text/*", "application/json",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            ))
                        },
                        onDismiss = { quickTasksOpen = false },
                        canControl = canStart && ui.draftImageIds.isEmpty() && ui.nlText.isBlank(),
                        onControl = {
                            quickTasksOpen = false
                            showControls = true
                        },
                        onScreen = {
                            quickTasksOpen = false
                            onScreen()
                        },
                        onCamera = {
                            quickTasksOpen = false
                            takePhoto(ui.activeTaskId)
                        },
                        onAttachImage = {
                            quickTasksOpen = false
                            web = false
                            imagePickerTaskId = ui.activeTaskId
                            imagePicker.launch(remainingImageSlots)
                        },
                        onRunSample = {
                            quickTasksOpen = false
                            onRunSample()
                        },
                    )
                }
            }
        }
    }
    if (modelPickerOpen && canChooseModel) {
        ModelPickerSheet(
            vendors = ui.vendors,
            currentId = ui.selectedVendor.vendor.id,
            onDismiss = { modelPickerOpen = false },
            onSelect = { id ->
                modelPickerOpen = false
                if (id != ui.selectedVendor.vendor.id) vm.selectVendor(id)
            },
            onSettings = {
                modelPickerOpen = false
                onConnectModel()
            },
        )
    }
    if (webSettings) WebSettings(ui.tavily, { webSettings = false }, vm::setSearchKey)
    if (memories) MemoriesSheet(ui.notes, ui.useNotes, vm::updateNotes) { memories = false }
    pendingNote?.let { note ->
        NoteEditor(ui.notes, "", note, { pendingNote = null }) {
            vm.confirmMemory(it, context.getString(R.string.notes_saved))
            pendingNote = null
        }
    }

}

private object ChatImagesPicker : ActivityResultContract<Int, List<Uri>>() {
    private val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    private val multiple = ActivityResultContracts.PickMultipleVisualMedia(MAX_CHAT_IMAGES_PER_MESSAGE)

    override fun createIntent(context: Context, input: Int): Intent = if (input == 1) {
        ActivityResultContracts.PickVisualMedia().createIntent(context, request)
    } else {
        ActivityResultContracts.PickMultipleVisualMedia(input).createIntent(context, request)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> = multiple.parseResult(resultCode, intent)
}

@Composable
private fun DraftImageStrip(
    imageIds: List<String>,
    imageStore: ChatImageStore,
    compact: Boolean,
    enabled: Boolean,
    onRemove: (String) -> Unit,
    onOpen: (Int) -> Unit,
) {
    if (imageIds.isEmpty()) return
    Row(
        modifier = Modifier.padding(top = McosSpace.md)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = McosSpace.md),
        horizontalArrangement = Arrangement.spacedBy(McosSpace.sm),
    ) {
        imageIds.forEachIndexed { index, id ->
            key(id) {
                Box(Modifier.size(if (compact) 56.dp else 84.dp)) {
                    ChatImagePreview(
                        id, imageStore, Modifier.fillMaxSize(),
                        label = stringResource(R.string.chat_attached, index + 1),
                        onOpen = { onOpen(index) },
                    )
                    FilledTonalIconButton(
                        onClick = { onRemove(id) },
                        enabled = enabled,
                        modifier = Modifier.align(Alignment.TopEnd).size(36.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.chat_remove, index + 1),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatHeader(
    model: String?,
    canChooseModel: Boolean,
    onChooseModel: () -> Unit,
    canCreate: Boolean,
    onOpenMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onNewTask: () -> Unit,
) {
    McosToolbar(
        navigation = {
            McosToolbarButton(SidebarIcon, stringResource(R.string.chat_open_sidebar), onOpenMenu)
        },
        field = {
            Row(
                Modifier.clip(CircleShape).clickable(enabled = canChooseModel, onClick = onChooseModel)
                    .heightIn(min = 48.dp).padding(horizontal = McosSpace.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(McosSpace.xs),
            ) {
                Text(
                    model ?: stringResource(R.string.chat_brand_name),
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    Icons.Default.KeyboardArrowDown, stringResource(R.string.chat_models), Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        actions = {
            if (canCreate) {
                McosToolbarButton(NewChatIcon, stringResource(R.string.workspace_new_chat), onNewTask)
            } else {
                McosToolbarButton(Icons.Default.Search, stringResource(R.string.workspace_search), onOpenSearch)
            }
        },
    )
}
