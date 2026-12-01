package com.example.phils_osophy.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.phils_osophy.data.local.NoteEntity
import com.example.phils_osophy.data.local.NoteFolderEntity
import com.example.phils_osophy.data.local.NoteType

@Composable
fun NotesScreen(
    folders: List<NoteFolderEntity>,
    notes: List<NoteEntity>,
    onCreateFolder: (String) -> Unit,
    onCreateNote: (folderKey: String?, title: String, type: NoteType) -> Unit,
    onUpdateNote: (NoteEntity, title: String, content: String, folderKey: String?) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onDeleteFolder: (NoteFolderEntity) -> Unit,
    onBackClick: () -> Unit
) {
    BackHandler(onBack = onBackClick)

    var selectedFolderKey by remember { mutableStateOf<String?>(null) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var pendingType by remember { mutableStateOf<NoteType?>(null) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }

    val visibleNotes = remember(notes, selectedFolderKey) {
        if (selectedFolderKey == null) notes
        else notes.filter { note -> note.folderKey == selectedFolderKey }
    }
    val selectedFolder = folders.firstOrNull { it.key == selectedFolderKey }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = selectedFolder?.name ?: "Notes",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { selectedFolderKey = null },
                        modifier = Modifier.weight(1f)
                    ) { Text("All notes") }
                    Button(
                        onClick = { showFolderDialog = true },
                        modifier = Modifier.weight(1f)
                    ) { Text("+ Folder") }
                }
            }

            if (folders.isNotEmpty()) {
                item {
                    Text(
                        text = "Folders",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(folders, key = { folder -> folder.key }) { folder ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedFolderKey = folder.key }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(folder.name, fontWeight = FontWeight.SemiBold)
                            TextButton(
                                onClick = {
                                    if (selectedFolderKey == folder.key) selectedFolderKey = null
                                    onDeleteFolder(folder)
                                }
                            ) { Text("Delete") }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { pendingType = NoteType.TEXT },
                        modifier = Modifier.weight(1f)
                    ) { Text("+ Note") }
                    Button(
                        onClick = { pendingType = NoteType.TODO },
                        modifier = Modifier.weight(1f)
                    ) { Text("+ To-do") }
                }
            }

            item {
                Text(
                    text = if (selectedFolder == null) "Recent notes" else "In this folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (visibleNotes.isEmpty()) {
                item {
                    Text(
                        "No notes yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(visibleNotes, key = { note -> note.key }) { note ->
                    NoteCard(
                        note = note,
                        onOpen = { editingNote = note },
                        onToggleTodo = { itemIndex ->
                            onUpdateNote(
                                note,
                                note.title,
                                toggleTodoItem(note.content, itemIndex),
                                note.folderKey
                            )
                        },
                        onDelete = { onDeleteNote(note) }
                    )
                }
            }
        }
    }

    if (showFolderDialog) {
        NameDialog(
            title = "New folder",
            label = "Folder name",
            onConfirm = { name ->
                onCreateFolder(name)
                showFolderDialog = false
            },
            onCancel = { showFolderDialog = false }
        )
    }

    pendingType?.let { type ->
        NameDialog(
            title = if (type == NoteType.TODO) "New to-do list" else "New note",
            label = "Title",
            onConfirm = { title ->
                onCreateNote(selectedFolderKey, title, type)
                pendingType = null
            },
            onCancel = { pendingType = null }
        )
    }

    editingNote?.let { note ->
        NoteEditDialog(
            note = note,
            folders = folders,
            onSave = { title, content, folderKey ->
                onUpdateNote(note, title, content, folderKey)
                editingNote = null
            },
            onCancel = { editingNote = null }
        )
    }
}

@Composable
private fun NoteCard(
    note: NoteEntity,
    onOpen: () -> Unit,
    onToggleTodo: (Int) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    note.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onDelete) { Text("Delete") }
            }

            if (note.type == NoteType.TODO.name) {
                parseTodoItems(note.content).take(8).forEachIndexed { index, item ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = item.done,
                            onCheckedChange = { onToggleTodo(index) }
                        )
                        Text(
                            text = item.text,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
                if (note.content.isBlank()) {
                    Text(
                        "Open to add checklist items.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    note.content.ifBlank { "Empty note" },
                    maxLines = 5,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    label: String,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit
) {
    var value by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                enabled = value.isNotBlank()
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

@Composable
private fun NoteEditDialog(
    note: NoteEntity,
    folders: List<NoteFolderEntity>,
    onSave: (String, String, String?) -> Unit,
    onCancel: () -> Unit
) {
    var title by remember(note.key) { mutableStateOf(note.title) }
    var content by remember(note.key) { mutableStateOf(note.content) }
    var folderKey by remember(note.key) { mutableStateOf(note.folderKey) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (note.type == NoteType.TODO.name) "Edit to-do" else "Edit note") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Title") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (note.type == NoteType.TODO.name) {
                                "Checklist: one item per line"
                            } else {
                                "Content"
                            }
                        )
                    },
                    minLines = 7,
                    maxLines = 14
                )
                if (folders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Move to folder:", fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { folderKey = null }) {
                        Text(if (folderKey == null) "✓ No folder" else "No folder")
                    }
                    folders.forEach { folder ->
                        TextButton(onClick = { folderKey = folder.key }) {
                            Text(if (folderKey == folder.key) "✓ ${folder.name}" else folder.name)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = if (note.type == NoteType.TODO.name) {
                        normalizeTodoContent(content)
                    } else content
                    onSave(title.trim(), normalized, folderKey)
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

private data class TodoItem(val done: Boolean, val text: String)

private fun parseTodoItems(content: String): List<TodoItem> =
    content.lines()
        .filter { line -> line.isNotBlank() }
        .map { line ->
            when {
                line.startsWith("[x] ") -> TodoItem(true, line.removePrefix("[x] "))
                line.startsWith("[ ] ") -> TodoItem(false, line.removePrefix("[ ] "))
                else -> TodoItem(false, line)
            }
        }

private fun normalizeTodoContent(content: String): String =
    parseTodoItems(content)
        .joinToString("\n") { item ->
            (if (item.done) "[x] " else "[ ] ") + item.text.trim()
        }

private fun toggleTodoItem(content: String, index: Int): String {
    val items = parseTodoItems(content).toMutableList()
    val item = items.getOrNull(index) ?: return content
    items[index] = item.copy(done = !item.done)
    return items.joinToString("\n") { current ->
        (if (current.done) "[x] " else "[ ] ") + current.text
    }
}
