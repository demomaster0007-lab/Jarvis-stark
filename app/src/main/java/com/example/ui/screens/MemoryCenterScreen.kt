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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.local.MemoryEntity
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.JarvisAmber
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
    val learningEnabled by viewModel.learningEnabled.collectAsStateWithLifecycle()
    val learnedCorrections by viewModel.learnedCorrections.collectAsStateWithLifecycle()

    var tabIndex by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showAddMemory by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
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
                subtitle = "Room local persistence, editing & permitted learning",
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
                            .clickable { tabIndex = idx }
                            .testTag("memory_tab_$idx"),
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
                    // Explicit Learning Toggle & Learned Corrections card
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("EXPLICIT FEEDBACK LEARNING", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                Text(
                                    "Store permitted corrections (e.g. preferred tone or phrasing) locally.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisTextMuted
                                )
                            }
                            Switch(
                                checked = learningEnabled,
                                onCheckedChange = { viewModel.setLearningEnabled(it) },
                                modifier = Modifier.testTag("memory_learning_switch"),
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        if (learnedCorrections.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Learned cues (${learnedCorrections.size}): ${learnedCorrections.take(3).joinToString(" • ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { viewModel.clearLearnedCorrections() },
                                    modifier = Modifier.testTag("clear_learned_cues_btn")
                                ) {
                                    Text("CLEAR", color = JarvisAmber)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                            placeholder = { Text("Semantic search across 10 categories...", color = JarvisTextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("memory_search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisCyan,
                                unfocusedBorderColor = JarvisBorderSubtle,
                                focusedTextColor = JarvisArcWhite,
                                unfocusedTextColor = JarvisTextPrimary
                            )
                        )
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.consolidateAndPruneMemories() }
                                .testTag("consolidate_memories_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisBorderBright)
                        ) {
                            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("DEDUPE", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val searchTokens = com.example.engine.UltronMemoryEngine.expandWithSynonyms(
                        com.example.engine.UltronMemoryEngine.tokenize(search)
                    )
                    val filtered = memories.filter { mem ->
                        if (search.isBlank()) return@filter true
                        val hay = "${mem.category} ${mem.keyLabel} ${mem.value}".lowercase()
                        hay.contains(search.trim(), true) || searchTokens.any { tok -> tok in hay }
                    }
                    if (filtered.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                            Text("No archived memories yet. Tap + or tell Ultron \"Remember my name is ...\" to store facts across 10 categories.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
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
                                val pLabel = when (mem.priority) {
                                    3 -> "PINNED"
                                    2 -> "HIGH"
                                    0 -> "LOW"
                                    else -> "NORMAL"
                                }
                                val ttlNote = mem.expiresAt?.let { " • TTL" } ?: ""
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${mem.category.uppercase()} • $pLabel$ttlNote • ${mem.keyLabel}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                            Spacer(Modifier.height(2.dp))
                                            Text(mem.value, style = MaterialTheme.typography.bodyLarge, color = JarvisArcWhite)
                                        }
                                        IconButton(
                                            onClick = { editingMemory = mem },
                                            modifier = Modifier.testTag("edit_memory_${mem.id}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit memory", tint = JarvisIce)
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteMemory(mem) },
                                            modifier = Modifier.testTag("delete_memory_${mem.id}")
                                        ) {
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
        var cat by remember { mutableStateOf("Preferences") }
        var key by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        var priority by remember { mutableIntStateOf(1) }
        var ttlDays by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAddMemory = false },
            title = { Text("Add Long-Term Memory (Secret-Guarded)") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Categories: ${com.example.engine.UltronMemoryEngine.CATEGORIES.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTextMuted
                    )
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Key (e.g. Workspace)") }, singleLine = true)
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Low", 1 to "Norm", 2 to "High", 3 to "Pin").forEach { (pVal, lbl) ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { priority = pVal },
                                shape = RoundedCornerShape(8.dp),
                                color = if (priority == pVal) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                border = BorderStroke(1.dp, if (priority == pVal) JarvisBorderBright else JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = ttlDays,
                        onValueChange = { ttlDays = it },
                        label = { Text("Expire after days (0 = permanent)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val days = ttlDays.toLongOrNull() ?: 0L
                    val ttlMs = if (days > 0L) days * 86_400_000L else null
                    viewModel.addMemory(cat, key, value, priority = priority, ttlMillis = ttlMs)
                    showAddMemory = false
                }) { Text("SAVE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showAddMemory = false }) { Text("CANCEL") } }
        )
    }

    editingMemory?.let { mem ->
        var cat by remember(mem.id) { mutableStateOf(mem.category) }
        var key by remember(mem.id) { mutableStateOf(mem.keyLabel) }
        var value by remember(mem.id) { mutableStateOf(mem.value) }
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            title = { Text("Edit Long-Term Memory") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Key") }, singleLine = true)
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateMemory(
                            mem.copy(
                                category = cat.trim().ifBlank { mem.category },
                                keyLabel = key.trim().ifBlank { mem.keyLabel },
                                value = value.trim()
                            )
                        )
                        editingMemory = null
                    },
                    modifier = Modifier.testTag("confirm_edit_memory_btn")
                ) { Text("UPDATE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { editingMemory = null }) { Text("CANCEL") } }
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
