package com.morainet.mcos.android.demo.shell

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.morainet.mcos.android.AppDeps
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.McosTheme
import com.morainet.mcos.android.demo.McosWarningColor
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.chat.AgentPage
import com.morainet.mcos.android.demo.chat.AssistantSheet
import com.morainet.mcos.android.demo.chat.ChatImageGallery
import com.morainet.mcos.android.demo.chat.ChatImageStore
import com.morainet.mcos.android.demo.chat.TaskLibraryPage
import com.morainet.mcos.android.demo.chat.TaskMenu
import com.morainet.mcos.android.demo.chat.WorkspaceDrawer
import com.morainet.mcos.android.demo.chat.drawerGestures
import com.morainet.mcos.android.demo.chat.PhoneConfirmation
import com.morainet.mcos.android.demo.chat.rememberDrawerMotion
import com.morainet.mcos.android.demo.control.PhoneCommand
import com.morainet.mcos.android.demo.marketplace.MarketplaceCard
import com.morainet.mcos.android.demo.marketplace.MarketplaceViewModel
import com.morainet.mcos.android.demo.marketplace.RecipeWizardDialog
import com.morainet.mcos.android.demo.marketplace.UpdateConsentDialog
import com.morainet.mcos.android.demo.mcp.McpPage
import com.morainet.mcos.android.demo.screen.ScreenReview
import com.morainet.mcos.android.demo.screen.CalendarTask
import com.morainet.mcos.android.demo.screen.CalendarTaskPanel
import com.morainet.mcos.android.demo.settings.SettingsPage
import com.morainet.mcos.android.demo.skills.SkillsPage
import com.morainet.mcos.android.demo.tools.DslInputCard
import com.morainet.mcos.android.demo.tools.OutputLog
import com.morainet.mcos.android.demo.tools.StatusBar
import com.morainet.mcos.android.demo.ui.McosPage
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarBack
import com.morainet.mcos.android.demo.ui.PageDescription
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsNavigationRow
import com.morainet.mcos.marketplace.PackageMetadata

/** Routes the Agent workspace and capability settings, and hosts Runtime approval dialogs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MCOSApp(
    deps: AppDeps,
    darkTheme: Boolean,
    assist: Boolean,
    closeAssist: () -> Unit,
    onGalleryVisibilityChanged: (Boolean) -> Unit,
    onChangeDarkTheme: (Boolean) -> Unit,
) {
    val vm: McosViewModel = viewModel()
    val context = LocalContext.current.applicationContext
    val imageStore = remember(context) { ChatImageStore(context) }
    // Bind the process runtime to this Activity's view model.
    val interruptedMessage = stringResource(R.string.task_interrupted)
    val feedback = ReplyFeedback(
        calendarQuota = stringResource(R.string.calendar_quota),
        calendarError = stringResource(R.string.calendar_error),
        calendarMissing = stringResource(R.string.calendar_missing),
        phoneDone = stringResource(R.string.control_done),
        openPhone = stringResource(R.string.control_plan_open),
        adjustMedia = stringResource(R.string.control_adjust_media),
        adjustLight = stringResource(R.string.control_adjust_light),
        setMedia = stringResource(R.string.control_plan_media),
        setBrightness = stringResource(R.string.control_plan_light),
        stopped = stringResource(R.string.reply_stopped),
        streamInterrupted = stringResource(R.string.reply_streaminterrupted),
        unreachable = stringResource(R.string.reply_unreachable),
        timeout = stringResource(R.string.reply_timeout),
        deadline = stringResource(R.string.reply_deadline),
        empty = stringResource(R.string.reply_empty),
    )
    LaunchedEffect(deps, imageStore, feedback, interruptedMessage) {
        vm.attach(deps, interruptedMessage, feedback, imageStore::read)
    }
    val ui by vm.uiState.collectAsState()
    val events by vm.events.collectAsState()

    // Marketplace (09-marketplace.md §7): search + install pipeline.
    val marketVm: MarketplaceViewModel = viewModel()
    LaunchedEffect(deps) { marketVm.attach(deps) }
    val marketUi by marketVm.uiState.collectAsState()
    // Installs/uninstalls mutate the registry at runtime — refresh the DSL
    // command palette (and plugin status bar) whenever they do.
    LaunchedEffect(marketUi.registryRevision) {
        if (marketUi.registryRevision > 0) vm.refreshCommandList()
    }

    // Pure view-local visibility toggles.
    var capture by rememberSaveable { mutableStateOf(false) }
    var previousScreen by rememberSaveable { mutableStateOf(false) }
    var showCommands by remember { mutableStateOf(false) }
    var showMarketplace by remember { mutableStateOf(false) }
    var showDeveloperTools by rememberSaveable { mutableStateOf(false) }
    var pendingInstall by remember { mutableStateOf<PackageMetadata?>(null) }

    // ── activity result bridge ─────────────────────────────────────────
    val resultLauncher = rememberLauncherForActivityResult(deps.resultBridge.contract) { result ->
        deps.resultBridge.onResult(result)
    }
    LaunchedEffect(resultLauncher) { deps.resultBridge.attach(resultLauncher) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    // On-demand runtime-permission prompts (04 §6.3): a handler that hits a
    // missing runtime grant (e.g. sys.device.location) prompts in-app through
    // the bridge instead of pointing the user at system settings. Headless
    // runs never attach a prompter; the command degrades honestly.
    val promptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> deps.permissionBridge.onResult(granted) }
    LaunchedEffect(promptLauncher) { deps.permissionBridge.attach { promptLauncher.launch(it) } }

    var page by rememberSaveable { mutableStateOf(ShellPage.AGENT) }
    var previewImageIds by rememberSaveable(ui.activeTaskId) { mutableStateOf(arrayListOf<String>()) }
    var previewStart by rememberSaveable(ui.activeTaskId) { mutableIntStateOf(0) }
    val galleryVisible = page == ShellPage.AGENT && previewImageIds.isNotEmpty()
    val closeGallery = { previewImageIds = arrayListOf() }
    val goBack = { page = page.parent() }
    BackHandler(page != ShellPage.AGENT || galleryVisible) {
        if (galleryVisible) closeGallery() else goBack()
    }
    SideEffect { onGalleryVisibilityChanged(galleryVisible) }
    val canSwitch = ui.tasksReady && !ui.isExecuting && !ui.preparingImage && !ui.preparingDocument &&
        ui.pendingAgentPlan == null && ui.pendingConfirmation == null

    McosTheme(dark = darkTheme) {
        val inspectionLabels = InspectionLabels(
            request = stringResource(R.string.workspace_inspection),
            found = stringResource(R.string.inspection_found),
            verified = stringResource(R.string.inspection_verified),
            cancelled = stringResource(R.string.inspection_cancelled),
        )
        val runSample = { vm.runInspectionTask(inspectionLabels) }
        val navigation = updateTransition(page.content, label = "shell-page")
        val drawerEnabled = !galleryVisible && navigation.currentState == ShellPage.AGENT &&
            page.content == ShellPage.AGENT
        val drawerOpen = page == ShellPage.MENU
        val drawer = rememberDrawerMotion(drawerOpen, drawerEnabled)
        val drawerList = rememberLazyListState()
        var managedId by rememberSaveable { mutableStateOf<String?>(null) }
        val manageTask: (String) -> Unit = { managedId = it }
        if (canSwitch && managedId != null) {
            ui.taskHistory.firstOrNull { it.id == managedId }?.let { entry ->
                TaskMenu(entry, { managedId = null }, vm::renameTask, vm::manageTask)
            }
        }
        val openDrawer = {
            if (ui.taskSearchQuery.isNotEmpty()) vm.searchTaskHistory("")
            page = ShellPage.MENU
        }
        Surface(
            Modifier.fillMaxSize().drawerGestures(drawer, drawerOpen, drawerEnabled) { open ->
                if (open) openDrawer() else goBack()
            },
            color = MaterialTheme.colorScheme.background,
        ) {
            val pageModifier = if (galleryVisible || page == ShellPage.MENU) {
                Modifier.clearAndSetSemantics { invisibleToUser() }
            } else {
                Modifier
            }
            navigation.WorkspacePages(pageModifier) { current ->
                if (current == ShellPage.SETTINGS || current == ShellPage.MODEL_SETUP) {
                    SettingsPage(vm = vm, ui = ui, onBack = goBack, onUseForChat = { page = ShellPage.AGENT })
                    return@WorkspacePages
                }
                if (current == ShellPage.AGENT) {
                    McosPage {
                        AgentPage(
                            vm = vm,
                            ui = ui,
                            canSwitch = canSwitch,
                            imageStore = imageStore,
                            onOpenImages = { ids, index ->
                                previewStart = index
                                previewImageIds = ArrayList(ids)
                            },
                            onOpenSearch = {
                                vm.searchTaskHistory("")
                                page = ShellPage.HOME_SEARCH
                            },
                            onOpenMenu = openDrawer,
                            onConnectModel = { page = ShellPage.MODEL_SETUP },
                            onRunSample = runSample,
                            onScreen = { previousScreen = false; capture = true },
                        )
                    }
                    return@WorkspacePages
                }
                McosPage(background = MaterialTheme.colorScheme.surfaceContainer) {
                    val toolbarTitle = when (current) {
                        ShellPage.SKILLS -> R.string.workspace_skills
                        ShellPage.MCP -> R.string.workspace_mcp_servers
                        ShellPage.TOOLS -> R.string.workspace_capabilities
                        else -> null
                    }
                    if (toolbarTitle != null) {
                        McosToolbar(title = stringResource(toolbarTitle), navigation = { McosToolbarBack(goBack) })
                    }
                    when (current) {
                        ShellPage.HISTORY, ShellPage.SEARCH, ShellPage.HOME_SEARCH -> TaskLibraryPage(
                            ui = ui,
                            canSwitch = canSwitch,
                            onBack = goBack,
                            openForSearch = current.isSearch,
                            backToDrawer = current.parent() == ShellPage.MENU,
                            canFocusSearch = transition.currentState == EnterExitState.Visible,
                            onSearch = vm::searchTaskHistory,
                            onManage = manageTask,
                            onBatch = vm::manageTasks,
                            onNewTask = {
                                vm.newTask()
                                page = ShellPage.AGENT
                            },
                            onOpenTask = { id ->
                                vm.selectTask(id)
                                page = ShellPage.AGENT
                            },
                        )

                        ShellPage.SKILLS -> SkillsPage(vm = vm, ui = ui)
                        ShellPage.MCP -> McpPage(vm = vm, ui = ui)
                        ShellPage.TOOLS -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            PageDescription(stringResource(R.string.workspace_capabilities_page_detail))
                            SettingsGroup {
                                SettingsNavigationRow(
                                    stringResource(R.string.workspace_skills), Icons.Default.Extension, { page = ShellPage.SKILLS },
                                )
                                SettingsDivider()
                                SettingsNavigationRow(
                                    stringResource(R.string.workspace_mcp_servers), Icons.Default.Hub, { page = ShellPage.MCP },
                                )
                                SettingsDivider()
                                SettingsNavigationRow(stringResource(R.string.workspace_permissions), Icons.Default.Notifications, {
                                    val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        arrayOf(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                            Manifest.permission.READ_MEDIA_IMAGES,
                                        )
                                    } else {
                                        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                                    }
                                    permissionLauncher.launch(needed)
                                })
                            }
                            Spacer(Modifier.height(McosSpace.xl))
                            SettingsGroup {
                                SettingsNavigationRow(
                                    stringResource(R.string.workspace_inspection), Icons.Default.Description,
                                    { page = ShellPage.AGENT; runSample() },
                                    enabled = canSwitch && ui.taskResumeAtMs == null,
                                    description = stringResource(R.string.workspace_inspection_detail),
                                )
                            }
                            Spacer(Modifier.height(McosSpace.xl))
                            MarketplaceCard(
                                vm = marketVm,
                                ui = marketUi,
                                show = showMarketplace,
                                onToggle = { showMarketplace = !showMarketplace },
                                onInstallRequest = { pendingInstall = it },
                            )
                            TextButton(onClick = { showDeveloperTools = !showDeveloperTools }) {
                                Text(if (showDeveloperTools) "Hide developer tools" else "Developer tools")
                            }
                            if (showDeveloperTools) {
                                StatusBar(ui = ui, show = showCommands, onToggle = { showCommands = !showCommands })
                                DslInputCard(vm = vm, ui = ui)
                                Spacer(Modifier.height(McosSpace.md))
                                OutputLog(
                                    events = events,
                                    onClear = { vm.clearLog() },
                                    modifier = Modifier.fillMaxWidth().height(320.dp),
                                )
                            }
                        }

                        ShellPage.AGENT, ShellPage.MENU, ShellPage.SETTINGS, ShellPage.MODEL_SETUP -> Unit
                    }
                }
            }
            if (galleryVisible) {
                ChatImageGallery(previewImageIds, previewStart, imageStore, onClose = closeGallery)
            }
            if (drawerEnabled && (drawerOpen || drawer.visible)) {
                WorkspaceDrawer(
                    motion = drawer,
                    listState = drawerList,
                    ui = ui,
                    canSwitch = canSwitch,
                    onDismiss = { if (drawerOpen) goBack() },
                    onNewTask = {
                        vm.newTask()
                        page = ShellPage.AGENT
                    },
                    onOpenTask = { id ->
                        vm.selectTask(id)
                        page = ShellPage.AGENT
                    },
                    onOpenSearch = { page = ShellPage.SEARCH },
                    onOpenHistory = {
                        vm.searchTaskHistory("")
                        page = ShellPage.HISTORY
                    },
                    onOpenModels = { page = ShellPage.SETTINGS },
                    onOpenCapabilities = { page = ShellPage.TOOLS },
                    onChangeDarkTheme = onChangeDarkTheme,
                    onManage = manageTask,
                )
            }
        }

        var assistantRequest by remember { mutableStateOf<String?>(null) }
        assistantRequest?.let { request ->
            val command = remember(request) { PhoneCommand.local(request, ui.selectedVendor.usable) }
            if (command != null && ui.nlText == request) {
                PhoneConfirmation(command, request, { assistantRequest = null }) {
                    assistantRequest = null
                    vm.confirmPhoneCommand(context, ui.activeTaskId, request, command)
                }
            } else LaunchedEffect(request) { assistantRequest = null }
        }
        if (assist && ui.pendingConfirmation == null && ui.pendingAgentPlan == null) {
            AssistantSheet(canSwitch, closeAssist, onScreen = {
                closeAssist()
                previousScreen = true
                capture = true
            }) { request ->
                if (canSwitch) {
                    closeAssist()
                    closeGallery()
                    page = ShellPage.AGENT
                    vm.newTask()
                    vm.onNlTextChange(request)
                    when {
                        PhoneCommand.local(request, ui.selectedVendor.usable) != null -> assistantRequest = request
                        ui.selectedVendor.usable -> vm.agentTurn()
                        else -> page = ShellPage.MODEL_SETUP
                    }
                }
            }
        }
        val calendar: CalendarTask = viewModel()
        val proposal by vm.calendarProposal.collectAsState()
        LaunchedEffect(proposal) { proposal?.let { calendar.begin(context, it) } }
        CalendarTaskPanel(calendar, vm::calendarProvider, vm::recordCalendarRevision, vm::finishCalendar)
        ScreenReview(
            capture, { capture = false }, canSwitch, previousScreen, ui.selectedVendor.usable,
            schedule = { bitmap, prompt ->
                closeAssist()
                closeGallery()
                page = ShellPage.AGENT
                vm.screenSchedule(bitmap, prompt)
            },
        ) { bitmap, prompt ->
            closeAssist()
            closeGallery()
            page = ShellPage.AGENT
            vm.newTask()
            vm.onNlTextChange(prompt)
            vm.prepareChatImages(vm.uiState.value.activeTaskId, listOf(bitmap)) {
                imageStore.save(it.copy(Bitmap.Config.ARGB_8888, false))
            }
        }
        ui.pendingConfirmation?.let { confirmation ->
            ActionApproval(confirmation, ui.inspectionRecordId, ui.phonePlan) { approved ->
                if (vm.uiState.value.pendingConfirmation === confirmation) vm.respondConfirmation(approved)
            }
        }
        ui.pendingAgentPlan?.let { preview ->
            PlanApproval(preview, vm.pendingPhoneId, vm::resumeAgentTurn)
        }

        // ── Marketplace install confirmation ─────────────────────────────
        // Shows the package's requested permissions (risk-tier colored) and
        // command previews before handing off to the install pipeline.
        pendingInstall?.let { meta ->
            AlertDialog(
                onDismissRequest = { pendingInstall = null },
                title = { Text("Install ${meta.name}?") },
                text = {
                    Column {
                        Text(
                            "${meta.packageId} v${meta.version}",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text("by ${meta.publisherName}", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(McosSpace.md))
                        if (meta.permissionsPreview.isEmpty()) {
                            Text("No permissions requested.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(
                                "Permissions:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            meta.permissionsPreview.forEach { entry ->
                                val tierColor = when (entry.riskTier) {
                                    "destructive" -> MaterialTheme.colorScheme.error
                                    "elevated" -> McosWarningColor
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Text(
                                    "• ${entry.type}:${entry.name} — ${entry.riskTier}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tierColor,
                                )
                                entry.justification?.let {
                                    Text(
                                        "    “$it”",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (meta.commandsPreview.isNotEmpty()) {
                            Spacer(Modifier.height(McosSpace.md))
                            Text(
                                "Commands: " + meta.commandsPreview.joinToString(", "),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(McosSpace.md))
                        Text(
                            "The artifact is verified (SHA-256 + publisher signature) before activation.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { marketVm.install(meta); pendingInstall = null }) { Text("Install") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingInstall = null }) { Text("Cancel") }
                },
            )
        }

        // ── Recipe install wizard (09-marketplace.md §8.3) ───────────────
        marketUi.recipePlan?.let { active ->
            RecipeWizardDialog(
                active = active,
                onCancel = { marketVm.cancelRecipe() },
                onSubmit = { bindings -> marketVm.submitRecipe(bindings) },
            )
        }

        // ── Update permission-diff consent (09-marketplace.md §7.2) ──────
        marketUi.pendingUpdate?.let { pending ->
            UpdateConsentDialog(
                pending = pending,
                onCancel = { marketVm.cancelUpdate() },
                onConfirm = { marketVm.confirmUpdate() },
            )
        }
    }
}
