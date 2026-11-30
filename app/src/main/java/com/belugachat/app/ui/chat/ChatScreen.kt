package com.belugachat.app.ui.chat

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.belugachat.app.R
import com.belugachat.app.data.AgentEntity
import com.belugachat.app.data.Role
import com.belugachat.app.ui.components.ConfirmDialog
import com.belugachat.app.ui.components.TextFieldDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit,
    onConnectDeepSeek: () -> Unit,
    onAddProvider: () -> Unit,
    onOpenMarketplace: () -> Unit,
    onOpenAgents: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val snackbar = remember { SnackbarHostState() }

    val conversations by vm.conversations.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val conversationId by vm.conversationId.collectAsState()
    val conversation by vm.conversation.collectAsState()
    val thread by vm.thread.collectAsState()
    val running by vm.running.collectAsState()
    val models by vm.models.collectAsState()
    val selected by vm.selectedModel.collectAsState()
    val reasoning by vm.reasoning.collectAsState()
    val providers by vm.providers.collectAsState()
    val draft by vm.draft.collectAsState()
    val attachments by vm.attachments.collectAsState()
    val attaching by vm.attaching.collectAsState()
    val skills by vm.skills.collectAsState()
    val agents by vm.agents.collectAsState()
    val selectedAgent by vm.selectedAgent.collectAsState()
    val settings by vm.settings.collectAsState()
    val chatPrompt by vm.chatPrompt.collectAsState()

    var showModels by remember { mutableStateOf(false) }
    var showAgentMenu by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var editingPrompt by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.notices.collect { snackbar.showSnackbar(it) } }
    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ChatDrawer(
                conversations = conversations,
                searchResults = searchResults,
                currentId = conversationId,
                onSearch = vm::search,
                onOpen = { vm.open(it); scope.launch { drawer.close() } },
                onNew = { vm.newChat(); scope.launch { drawer.close() } },
                onRename = vm::rename,
                onPin = vm::togglePin,
                onDelete = vm::delete,
                onSettings = { scope.launch { drawer.close() }; onOpenSettings() },
                onMarketplace = { scope.launch { drawer.close() }; onOpenMarketplace() },
            )
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            Icon(Icons.Outlined.Menu, "Chats")
                        }
                    },
                    title = {
                        val hasCustom = selectedAgent != null || !chatPrompt.isNullOrBlank()
                        val agentLabel = selectedAgent?.name ?: if (!chatPrompt.isNullOrBlank()) "Custom" else "Default"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                onClick = { showModels = true },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f, fill = false).height(34.dp),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_beluga_mark),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        selected?.model?.displayName ?: "Choose model",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        Icons.Outlined.ExpandMore,
                                        contentDescription = "Select model",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Box {
                                Surface(
                                    onClick = { showAgentMenu = true },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (hasCustom) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.widthIn(max = 128.dp).height(34.dp),
                                ) {
                                    Row(
                                        Modifier.padding(start = 9.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Outlined.SmartToy,
                                            contentDescription = null,
                                            tint = if (hasCustom) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            agentLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (hasCustom) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Icon(
                                            Icons.Outlined.ExpandMore,
                                            contentDescription = "Select agent",
                                            modifier = Modifier.size(16.dp),
                                            tint = if (hasCustom) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                DropdownMenu(expanded = showAgentMenu, onDismissRequest = { showAgentMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Default") },
                                        trailingIcon = {
                                            if (!hasCustom) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            showAgentMenu = false
                                            vm.selectAgent(null)
                                        },
                                    )
                                    if (agents.isNotEmpty()) {
                                        HorizontalDivider()
                                        agents.forEach { agent ->
                                            val isSelected = selectedAgent?.id == agent.id
                                            DropdownMenuItem(
                                                text = { Text(agent.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                leadingIcon = { Icon(Icons.Outlined.SmartToy, null, Modifier.size(18.dp)) },
                                                trailingIcon = {
                                                    if (isSelected) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                                },
                                                onClick = {
                                                    showAgentMenu = false
                                                    vm.selectAgent(agent)
                                                },
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Edit instructions…") },
                                        leadingIcon = { Icon(Icons.Outlined.Tune, null, Modifier.size(18.dp)) },
                                        onClick = {
                                            showAgentMenu = false
                                            editingPrompt = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Manage agents") },
                                        leadingIcon = { Icon(Icons.Outlined.Settings, null, Modifier.size(18.dp)) },
                                        onClick = {
                                            showAgentMenu = false
                                            onOpenAgents()
                                        },
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = vm::newChat) {
                            Icon(Icons.Outlined.Add, "New chat")
                        }
                        if (conversation != null && thread.isNotEmpty()) {
                            Box {
                                IconButton(onClick = { menu = true }) {
                                    Icon(Icons.Outlined.MoreVert, "More")
                                }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    val conv = conversation
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                                        onClick = { menu = false; renaming = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (conv?.pinned == true) "Unpin" else "Pin") },
                                        leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                                        onClick = { menu = false; conv?.let(vm::togglePin) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share as Markdown") },
                                        leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                        onClick = {
                                            menu = false
                                            scope.launch {
                                                val (title, text) = vm.exportMarkdown() ?: return@launch
                                                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                                                    .putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text)
                                                context.startActivity(Intent.createChooser(intent, "Share chat"))
                                            }
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                        onClick = { menu = false; deleting = true },
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            modifier = Modifier.imePadding(),
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Box(Modifier.weight(1f)) {
                    if (thread.isEmpty()) {
                        Welcome(
                            hasProviders = providers.isNotEmpty(),
                            hasModels = models.isNotEmpty(),
                            typing = draft.isNotBlank(),
                            onConnectDeepSeek = onConnectDeepSeek,
                            onChooseProvider = onAddProvider,
                            onOpenProviders = onOpenProviders,
                            onSuggestion = { vm.draft.value = it },
                        )
                    } else {
                        Thread(vm, thread, running)
                    }
                }
                Composer(
                    text = draft,
                    onTextChange = { vm.draft.value = it },
                    attachments = attachments,
                    attaching = attaching,
                    skills = skills,
                    running = running,
                    selectedPreset = selected?.provider?.preset,
                    hasCustomPrompt = !chatPrompt.isNullOrBlank() || selectedAgent != null,
                    memoryEnabled = settings.memoryEnabled,
                    onEditInstructions = { editingPrompt = true },
                    onToggleMemory = vm::toggleMemory,
                    onAttach = vm::attach,
                    onRemove = vm::removeAttachment,
                    onSend = vm::send,
                    onStop = vm::stop,
                )
            }
        }
    }

    if (showModels) {
        ModelSheet(models, selected, reasoning, vm::selectModel, vm::setReasoning, onOpenProviders) { showModels = false }
    }
    val conv = conversation
    if (renaming && conv != null) {
        TextFieldDialog("Rename chat", conv.title, "Title", onConfirm = { vm.rename(conv, it) }, onDismiss = { renaming = false })
    }
    if (editingPrompt) {
        ChatInstructionsDialog(
            initialInstructions = chatPrompt ?: settings.systemPrompt,
            currentAgent = selectedAgent,
            hasOverride = selectedAgent != null || !chatPrompt.isNullOrBlank(),
            onReset = {
                vm.selectAgent(null)
                editingPrompt = false
            },
            onSave = { instructions, agentName ->
                val updateId = if (selectedAgent != null && agentName != null && agentName.trim() == selectedAgent?.name) {
                    selectedAgent?.id
                } else {
                    null
                }
                vm.saveChatInstructions(instructions, agentName, updateId)
                editingPrompt = false
            },
            onDismiss = { editingPrompt = false },
        )
    }
    if (deleting && conv != null) {
        ConfirmDialog("Delete chat?", "“${conv.title}” and all its branches will be deleted.", "Delete", { vm.delete(conv) }, { deleting = false })
    }
}

@Composable
private fun ChatInstructionsDialog(
    initialInstructions: String,
    currentAgent: AgentEntity?,
    hasOverride: Boolean,
    onReset: () -> Unit,
    onSave: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var instructions by remember { mutableStateOf(initialInstructions) }
    var saveAsAgent by remember { mutableStateOf(currentAgent != null) }
    var agentName by remember { mutableStateOf(currentAgent?.name.orEmpty()) }
    val valid = !saveAsAgent || (agentName.isNotBlank() && instructions.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chat instructions") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    when {
                        currentAgent != null -> "Active agent: ${currentAgent.name}"
                        hasOverride -> "Using custom instructions for this chat"
                        else -> "Using default system prompt"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("System prompt for this chat") },
                    shape = RoundedCornerShape(14.dp),
                    minLines = 4,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Save as reusable agent",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = saveAsAgent, onCheckedChange = { saveAsAgent = it })
                }
                if (saveAsAgent) {
                    OutlinedTextField(
                        value = agentName,
                        onValueChange = { agentName = it },
                        label = { Text("Agent name") },
                        placeholder = { Text("e.g., Code Reviewer") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasOverride) {
                    TextButton(onClick = onReset) { Text("Reset") }
                }
                TextButton(
                    onClick = { onSave(instructions, if (saveAsAgent) agentName else null) },
                    enabled = valid,
                ) { Text("Save") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Thread(vm: ChatViewModel, thread: List<ThreadItem>, running: Boolean) {
    // Reversed layout keeps the newest message anchored to the bottom while it streams
    // and when the keyboard opens; scrolling up stays put.
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val atBottom by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < 40 } }
    LaunchedEffect(thread.size) { if (thread.isNotEmpty()) list.scrollToItem(0) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = list, reverseLayout = true, contentPadding = PaddingValues(vertical = 12.dp), modifier = Modifier.fillMaxSize()) {
            items(thread.asReversed(), key = { it.message.id }) { item ->
                if (item.message.role == Role.USER) {
                    UserMessage(item, busy = running, onEdit = { vm.edit(item.message.id, it) }, onSwitch = { vm.switchVersion(item.message.id, it) })
                } else {
                    AssistantMessage(
                        item, busy = running,
                        onRegenerate = { vm.regenerate(item.message.id) },
                        onBranch = { vm.branch(item.message.id) },
                        onSwitch = { vm.switchVersion(item.message.id, it) },
                        onApprove = vm::approve,
                    )
                }
            }
        }
        if (!atBottom) {
            SmallFloatingActionButton(
                onClick = { scope.launch { list.animateScrollToItem(0) } },
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) { Icon(Icons.Outlined.ArrowDownward, "Jump to latest") }
        }
    }
}

@Composable
private fun Welcome(
    hasProviders: Boolean,
    hasModels: Boolean,
    typing: Boolean,
    onConnectDeepSeek: () -> Unit,
    onChooseProvider: () -> Unit,
    onOpenProviders: () -> Unit,
    onSuggestion: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.ic_beluga_badge),
            contentDescription = "Beluga Chat",
            modifier = Modifier.size(60.dp),
        )
        Spacer(Modifier.size(16.dp))
        Text(
            if (hasModels) "How can I help?" else "Welcome to Beluga Chat",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(8.dp))
        if (!hasProviders) {
            Text(
                "Bring your own API key. Private, local, no daily limits.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(20.dp))
            Button(
                onClick = onConnectDeepSeek,
                modifier = Modifier.fillMaxWidth().widthIn(max = 320.dp),
            ) {
                Icon(Icons.Outlined.Key, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Connect DeepSeek")
            }
            Spacer(Modifier.size(8.dp))
            OutlinedButton(
                onClick = onChooseProvider,
                modifier = Modifier.fillMaxWidth().widthIn(max = 320.dp),
            ) {
                Text("Choose another provider")
            }
            Spacer(Modifier.size(6.dp))
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://belugachat.app/guides/deepseek")))
                    }
                },
            ) {
                Text("Need an API key? 2-minute setup guide")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(14.dp))
            }
        } else if (!hasModels) {
            Text(
                "Switch on at least one model for your provider to start chatting.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(20.dp))
            Button(onClick = onOpenProviders) {
                Icon(Icons.Outlined.Key, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose models")
            }
        } else if (!typing) {
            Spacer(Modifier.size(16.dp))
            listOf(
                "Explain a concept simply",
                "Summarize a document I attach",
                "Search the web for today's top news",
                "/goal Plan a product launch end to end",
                "/deepsearch Compare the best phones for me",
                "/skill-creator Create a skill for my workflow",
            ).forEach { suggestion ->
                Surface(
                    onClick = { onSuggestion(suggestion) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(vertical = 4.dp),
                ) {
                    Text(suggestion, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
        }
    }
}
