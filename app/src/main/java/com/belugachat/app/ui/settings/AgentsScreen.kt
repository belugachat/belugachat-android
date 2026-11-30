package com.belugachat.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.belugachat.app.data.AgentEntity
import com.belugachat.app.ui.components.Card
import com.belugachat.app.ui.components.ConfirmDialog
import com.belugachat.app.ui.components.EmptyState
import com.belugachat.app.ui.components.SubScreen

@Composable
fun AgentsScreen(vm: ManageViewModel, onBack: () -> Unit) {
    val agents by vm.agents.collectAsState()
    val snackbar = rememberNotices(vm)
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AgentEntity?>(null) }
    var deleting by remember { mutableStateOf<AgentEntity?>(null) }

    SubScreen(
        title = "Saved agents",
        onBack = onBack,
        snackbar = snackbar,
        floating = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("New agent") },
            )
        },
    ) { padding ->
        if (agents.isEmpty()) {
            EmptyState(
                Icons.Outlined.SmartToy,
                "No saved agents yet",
                "Save custom chat instructions as reusable agents, then switch between them anytime from the dropdown in the chat top bar.",
                Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            ) {
                items(agents, key = { it.id }) { agent ->
                    Card(Modifier.padding(bottom = 10.dp)) {
                        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    agent.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { editing = agent }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Edit, "Edit agent", Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleting = agent }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        "Delete agent",
                                        Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            Text(
                                agent.instructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        val target = editing
        AgentEditDialog(
            initialName = target?.name.orEmpty(),
            initialInstructions = target?.instructions.orEmpty(),
            isEdit = target != null,
            onSave = { name, instructions -> vm.saveAgent(target?.id, name, instructions) },
            onDismiss = { creating = false; editing = null },
        )
    }

    deleting?.let { agent ->
        ConfirmDialog(
            title = "Delete “${agent.name}”?",
            body = "Existing chats using this agent will keep their current prompt text.",
            confirm = "Delete",
            onConfirm = { vm.deleteAgent(agent) },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun AgentEditDialog(
    initialName: String,
    initialInstructions: String,
    isEdit: Boolean,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var instructions by remember { mutableStateOf(initialInstructions) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit agent" else "New agent") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Agent name") },
                    placeholder = { Text("e.g., Code Reviewer, Translator") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions") },
                    placeholder = { Text("System prompt for this agent") },
                    shape = RoundedCornerShape(14.dp),
                    minLines = 4,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, instructions); onDismiss() },
                enabled = name.isNotBlank() && instructions.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
