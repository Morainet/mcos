package com.morainet.mcos.android.demo.chat

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.AgentProgress
import com.morainet.mcos.android.demo.shell.MAX_CHAT_IMAGES_PER_MESSAGE
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.shell.McosViewModel
import com.morainet.mcos.android.demo.ui.NavigationButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AgentPage(
    vm: McosViewModel,
    ui: McosUiState,
    canSwitch: Boolean,
    imageStore: ChatImageStore,
    onOpenMenu: () -> Unit,
    onConnectModel: () -> Unit,
) {
    val canStart = canSwitch && ui.taskResumeAtMs == null
    val canRun = canStart && (ui.nlText.isNotBlank() || ui.draftImageIds.isNotEmpty())
    val remainingImageSlots = MAX_CHAT_IMAGES_PER_MESSAGE - ui.draftImageIds.size
    val inlineProgress = when (ui.agentProgress) {
        AgentProgress.WAITING_FOR_MODEL, AgentProgress.SLOW_MODEL_RESPONSE ->
            ui.agentProgress.label.takeIf { ui.transcript.isNotEmpty() }
        else -> null
    }
    var quickTasksOpen by rememberSaveable { mutableStateOf(false) }
    var imagePickerTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ChatImagesPicker) { uris ->
        val taskId = imagePickerTaskId
        imagePickerTaskId = null
        if (taskId != null) vm.prepareChatImages(taskId, uris, imageStore::import)
    }
    val focus = LocalFocusManager.current
    val submit: () -> Unit = {
        if (canRun) {
            focus.clearFocus()
            if (ui.selectedVendor.usable) vm.agentTurn() else onConnectModel()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 240.dp
        val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            if (!compact || !keyboardVisible) {
                ChatHeader(
                    canCreate = canSwitch &&
                        (ui.transcript.isNotEmpty() || ui.nlText.isNotBlank() || ui.draftImageIds.isNotEmpty()),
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
                Box(feed.padding(horizontal = McosSpace.xl), contentAlignment = Alignment.Center) {
                    if (!compact) EmptyConversation()
                }
            } else {
                key(ui.activeTaskId) {
                    TaskConversation(
                        messages = ui.transcript + listOfNotNull(ui.streamingReply),
                        outcome = ui.lastAgentOutcome,
                        inlineProgress = inlineProgress,
                        canRestoreRequest = canStart && ui.nlText.isEmpty() && ui.draftImageIds.isEmpty(),
                        onRestoreRequest = vm::restoreRequestForEditing,
                        imageStore = imageStore,
                        modifier = feed,
                    )
                }
            }
            if (inlineProgress == null) {
                val progress = ui.agentProgress?.label
                if (progress != null) {
                    TaskProgress(progress)
                } else if (!ui.agentWorking && ui.taskResumeAtMs != null) {
                    TaskProgress("Waiting to resume", spinning = false)
                }
            }
            TaskComposer(
                text = ui.nlText,
                enabled = ui.tasksReady,
                canRun = canRun,
                running = ui.agentWorking,
                maxLines = if (compact) 2 else 5,
                attachment = {
                    DraftImageStrip(ui.draftImageIds, imageStore, canSwitch, vm::removeChatImage)
                    val status = if (ui.preparingImage) "Preparing images…" else ui.imageError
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
        }
    }
    if (quickTasksOpen) {
        QuickTasksSheet(
            canRunSample = canStart,
            canAttachImage = canStart && remainingImageSlots > 0,
            onDismiss = { quickTasksOpen = false },
            onAttachImage = {
                quickTasksOpen = false
                imagePickerTaskId = ui.activeTaskId
                imagePicker.launch(remainingImageSlots)
            },
            onRunSample = {
                quickTasksOpen = false
                vm.runInspectionTask()
            },
        )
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
    enabled: Boolean,
    onRemove: (String) -> Unit,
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
                Box(Modifier.size(84.dp)) {
                    ChatImagePreview(id, imageStore, Modifier.fillMaxSize(), label = "Attached image ${index + 1}")
                    FilledTonalIconButton(
                        onClick = { onRemove(id) },
                        enabled = enabled,
                        modifier = Modifier.align(Alignment.TopEnd).size(36.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Remove image ${index + 1}",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatImagePreview(imageId: String, imageStore: ChatImageStore, modifier: Modifier, label: String) {
    var bitmap by remember(imageId, imageStore) { mutableStateOf<Bitmap?>(null) }
    var loaded by remember(imageId, imageStore) { mutableStateOf(false) }
    LaunchedEffect(imageId, imageStore) {
        bitmap = withContext(Dispatchers.IO) {
            imageStore.read(imageId)?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 2 })
            }
        }
        loaded = true
    }
    val preview = bitmap
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(McosRadius.md),
        color = if (preview == null) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
    ) {
        if (preview == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (loaded) "Image unavailable" else "Loading image…",
                    modifier = Modifier.padding(McosSpace.xs),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Image(
                bitmap = preview.asImageBitmap(),
                contentDescription = label,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

@Composable
private fun EmptyConversation() {
    val palette = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(66.dp).background(palette.primaryContainer, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(54.dp),
            )
        }
        Spacer(Modifier.height(McosSpace.xl))
        Text(
            "What would you like to do?",
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ChatHeader(canCreate: Boolean, onOpenMenu: () -> Unit, onNewTask: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        NavigationButton(Icons.Default.Menu, "Task menu", onOpenMenu)
        NavigationButton(Icons.Default.EditNote, "New task", onNewTask, enabled = canCreate)
    }
}

@Composable
private fun TaskComposer(
    text: String,
    enabled: Boolean,
    canRun: Boolean,
    running: Boolean,
    maxLines: Int,
    attachment: @Composable () -> Unit,
    onOpenQuickTasks: () -> Unit,
    onTextChange: (String) -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
        verticalAlignment = Alignment.Bottom,
    ) {
        NavigationButton(Icons.Default.Add, "Quick tasks", onOpenQuickTasks)
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, palette.outlineVariant),
            color = palette.surface,
            shadowElevation = 1.dp,
        ) {
            Column {
                attachment()
                Row(
                    Modifier.fillMaxWidth().padding(start = 14.dp, end = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics { contentDescription = "Describe a task" },
                        cursorBrush = SolidColor(palette.primary),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onSurface),
                        maxLines = maxLines,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onRun() }),
                        decorationBox = { field ->
                            Box(
                                Modifier.padding(end = McosSpace.xs, top = 12.dp, bottom = 12.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (text.isEmpty()) {
                                    Text(
                                        "Describe a task",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.onSurfaceVariant,
                                    )
                                }
                                field()
                            }
                        },
                    )
                    val canAct = running || canRun
                    IconButton(
                        onClick = if (running) onStop else onRun,
                        enabled = canAct,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = palette.onPrimary,
                            disabledContentColor = palette.outline,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(
                            Modifier.size(34.dp).background(
                                if (canAct) palette.primary else palette.surfaceVariant,
                                CircleShape,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (running) Icons.Default.Stop else Icons.Default.ArrowUpward,
                                contentDescription = if (running) "Stop" else "Run task",
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
