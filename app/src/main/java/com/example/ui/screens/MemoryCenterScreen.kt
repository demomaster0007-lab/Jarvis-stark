package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenCore: () -> Unit
) {
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()

    var tabIndex by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showAddMemory by remember { mutableStateOf(false) }
    var showAddNote by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp
        val compactHeight = maxHeight < 520.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Memory Center",
                subtitle = "Room local encrypted-ready persistence",
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = {
                            when (tabIndex) {
                                0 -> showAddMemory = true
                                1 -> showAddNote = true
                                else -> viewModel.startNewConversation()
                            }
                        },
                        modifier = Modifier.testTag("memory_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add entry", tint = JarvisCyan)
                    }
                }
            )

            // Tabs (>= 48.dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("MEMORY (${memories.size})", "NOTES (${notes.size})", "HISTORY (${conversations.size})").forEachIndexed { idx, label ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { tabIndex = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tabIndex == idx) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (tabIndex == idx) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (tabIndex == idx) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))

            when (tabIndex) {
                0 -> {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                        placeholder = { Text("Search memories...", color = JarvisTextMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JarvisCyan,
                            unfocusedBorderColor = JarvisBorderSubtle,
                            focusedTextColor = JarvisArcWhite,
                            unfocusedTextColor = JarvisTextPrimary
                        )
                    )
                    Spacer(Modifier.height(6.dp))
                    val filtered = memories.filter {
                        search.isBlank() ||
                            it.keyLabel.contains(search, true) ||
                            it.value.contains(search, true) ||
                            it.category.contains(search, true)
                    }
                    if (filtered.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                            Text("No archived memories yet. Tap + or tell Ultron \"Remember my name is ...\" to store facts.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            gridItems(filtered, key = { it.id }) { mem ->
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${mem.category.uppercase()} • ${mem.keyLabel}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                            Spacer(Modifier.height(2.dp))
                                            Text(mem.value, style = MaterialTheme.typography.bodyLarge, color = JarvisArcWhite)
                                        }
                                        IconButton(onClick = { viewModel.deleteMemory(mem) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = JarvisCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val settings by viewModel.settings.collectAsStateWithLifecycle()
                    val completedCount = notes.count { it.isCompleted }
                    val totalCount = notes.size
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("PRODUCTIVITY PROGRESS", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                                        Text(
                                            "$completedCount / $totalCount tasks done • Focus Mode ${if (settings.focusModeEnabled) "ON" else "OFF"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = JarvisTextSecondary
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clickable { viewModel.updateSettings { it.copy(focusModeEnabled = !it.focusModeEnabled) } },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (settings.focusModeEnabled) JarvisEmerald.copy(alpha = 0.2f) else JarvisGlass,
                                        border = BorderStroke(1.dp, if (settings.focusModeEnabled) JarvisEmerald else JarvisBorderSubtle)
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                            Text(if (settings.focusModeEnabled) "FOCUS ON" else "FOCUS OFF", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                        }
                                    }
                                }
                            }
                        }
                        if (notes.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("No notes, to-dos, or reminders yet. Tap + to create one with optional WorkManager notification.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                                }
                            }
                        } else {
                            gridItems(notes, key = { it.id }) { note ->
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { viewModel.toggleNoteDone(note) }) {
                                            Icon(
                                                if (note.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Toggle complete",
                                                tint = if (note.isCompleted) JarvisEmerald else JarvisIce
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${note.kind} • P${note.priority}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                            Text(
                                                note.title,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    textDecoration = if (note.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = if (note.isCompleted) JarvisTextMuted else JarvisArcWhite
                                            )
                                            if (note.details.isNotBlank()) {
                                                Text(note.details, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteNote(note) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = JarvisCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        gridItems(conversations, key = { it.id }) { conv ->
                            val active = conv.id == activeConvId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectConversation(conv.id)
                                        onOpenCore()
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) JarvisCyan.copy(alpha = 0.16f) else JarvisGlass,
                                border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(conv.title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                        Text(fmt.format(Date(conv.updatedAt)), style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                    }
                                    if (active) {
                                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMemory) {
        var cat by remember { mutableStateOf("Preference") }
        var key by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMemory = false },
            title = { Text("Add Long-Term Memory") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Key (e.g. Name)") }, singleLine = true)
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addMemory(cat, key, value)
                    showAddMemory = false
                }) { Text("SAVE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showAddMemory = false }) { Text("CANCEL") } }
        )
    }

    if (showAddNote) {
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var isReminder by remember { mutableStateOf(false) }
        var delayMin by remember { mutableStateOf("30") }
        AlertDialog(
            onDismissRequest = { showAddNote = false },
            title = { Text("Add Note / Reminder") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isReminder, onCheckedChange = { isReminder = it })
                        Text("Schedule notification reminder")
                    }
                    if (isReminder) {
                        OutlinedTextField(value = delayMin, onValueChange = { delayMin = it }, label = { Text("Notify in (minutes)") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addNote(
                        kind = if (isReminder) "REMINDER" else "NOTE",
                        title = title,
                        details = details,
                        delayMinutes = if (isReminder) delayMin.toLongOrNull() ?: 30L else null
                    )
                    showAddNote = false
                }) { Text("SAVE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showAddNote = false }) { Text("CANCEL") } }
        )
    }
}
