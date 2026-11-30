package com.belugachat.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.belugachat.app.data.MemoryCategory
import com.belugachat.app.data.MemoryEntity
import com.belugachat.app.ui.components.Card
import com.belugachat.app.ui.components.ConfirmDialog
import com.belugachat.app.ui.components.EmptyState
import com.belugachat.app.ui.components.SubScreen
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MemoryScreen(vm: ManageViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val memories by vm.memories.collectAsState()
    val snackbar = rememberNotices(vm)
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MemoryEntity?>(null) }
    var clearing by remember { mutableStateOf(false) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }

    SubScreen(
        title = "Memory",
        onBack = onBack,
        snackbar = snackbar,
        actions = {
            if (memories.isNotEmpty()) {
                IconButton(onClick = { clearing = true }) {
                    Icon(Icons.Outlined.DeleteSweep, "Clear all memories")
                }
            }
        },
        floating = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("Add memory") },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Card(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Use memory", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Let the AI save short notes about you across chats and recall them automatically. Stored locally on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.memoryEnabled, onCheckedChange = vm::setMemoryEnabled)
                }
            }

            if (memories.isEmpty()) {
                EmptyState(
                    Icons.Outlined.Psychology,
                    "No memories yet",
                    "As you chat with Memory on, the assistant saves helpful facts and preferences here. You can also add notes manually.",
                )
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search memories") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Clear") }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
                val filtered = remember(memories, query) {
                    val q = query.trim()
                    if (q.isEmpty()) memories
                    else memories.filter {
                        it.content.contains(q, ignoreCase = true) ||
                            MemoryCategory.label(it.category).contains(q, ignoreCase = true)
                    }
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                ) {
                    items(filtered, key = { it.id }) { memory ->
                        val date = Instant.ofEpochMilli(memory.updatedAt)
                            .atZone(ZoneId.systemDefault())
                            .format(dateFmt)
                        Card(Modifier.padding(bottom = 8.dp)) {
                            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            MemoryCategory.label(memory.category),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        date,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { editing = memory }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Outlined.Edit, "Edit memory", Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { vm.deleteMemory(memory) }, modifier = Modifier.size(36.dp)) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            "Delete memory",
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                Text(
                                    memory.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 6.dp, end = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        val target = editing
        MemoryEditDialog(
            initialContent = target?.content.orEmpty(),
            initialCategory = target?.category ?: MemoryCategory.GENERAL,
            isEdit = target != null,
            onSave = { content, category -> vm.saveMemory(target?.id, content, category) },
            onDismiss = { creating = false; editing = null },
        )
    }

    if (clearing) {
        ConfirmDialog(
            title = "Clear all memories?",
            body = "All ${memories.size} saved memories will be permanently deleted.",
            confirm = "Clear all",
            onConfirm = vm::clearMemories,
            onDismiss = { clearing = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditDialog(
    initialContent: String,
    initialCategory: String,
    isEdit: Boolean,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var content by remember { mutableStateOf(initialContent) }
    var category by remember { mutableStateOf(initialCategory) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit memory" else "Add memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note") },
                    placeholder = { Text("e.g., Prefers concise Kotlin examples") },
                    shape = RoundedCornerShape(14.dp),
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemoryCategory.all.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(MemoryCategory.label(cat)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(content, category); onDismiss() },
                enabled = content.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
