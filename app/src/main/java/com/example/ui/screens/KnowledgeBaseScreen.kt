package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.KnowledgeItemEntity
import com.example.ui.components.HudGlassCard
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

@Composable
fun KnowledgeBaseScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val items by viewModel.knowledgeItems.collectAsStateWithLifecycle()
    val aiBusy by viewModel.knowledgeAiBusy.collectAsStateWithLifecycle()
    val aiOutput by viewModel.knowledgeAiOutput.collectAsStateWithLifecycle()

    val folders = listOf("All", "Personal", "Work", "Study", "Code", "Research")
    var selectedFolder by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var qaQuestion by remember { mutableStateOf("") }
    var selectedItem by remember { mutableStateOf<KnowledgeItemEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val targetFolder = if (selectedFolder == "All") "Research" else selectedFolder
            viewModel.importKnowledgeFromUri(uri, targetFolder)
        }
    }

    val filtered = remember(items, selectedFolder, searchQuery) {
        items.filter { item ->
            val folderOk = selectedFolder == "All" || item.folder.equals(selectedFolder, ignoreCase = true)
            val queryOk = searchQuery.isBlank() ||
                item.title.contains(searchQuery, true) ||
                item.tags.contains(searchQuery, true) ||
                item.content.contains(searchQuery, true)
            folderOk && queryOk
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        val wideLandscape = maxWidth >= 700.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("kb_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = JarvisCyan)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("KNOWLEDGE BASE", style = MaterialTheme.typography.headlineMedium, color = JarvisArcWhite)
                    Text("${items.size} indexed documents, notes & research briefs", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("text/*", "application/pdf")) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("kb_import_btn")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, tint = JarvisIce)
                    Spacer(Modifier.width(4.dp))
                    Text("IMPORT")
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("kb_add_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("NEW")
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                folders.forEach { folder ->
                    val active = selectedFolder == folder
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { selectedFolder = folder }
                            .testTag("kb_folder_$folder")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(folder, style = MaterialTheme.typography.labelMedium, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            @Composable
            fun LibraryListPane(modifier: Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = { Text("Filter by title, tag, or body...", color = JarvisTextMuted) },
                        modifier = Modifier.fillMaxWidth().testTag("kb_search_input")
                    )
                    if (filtered.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No knowledge entries match yet. Tap NEW or IMPORT (TXT, MD, PDF) to build your local knowledge library.",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextSecondary
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filtered, key = { it.id }) { item ->
                                val isSel = selectedItem?.id == item.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) JarvisCyan.copy(alpha = 0.16f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (isSel) JarvisBorderBright else JarvisBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedItem = item }
                                        .testTag("kb_item_${item.id}")
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${item.folder}${if (item.tags.isNotBlank()) " • #${item.tags}" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = JarvisCyan,
                                                maxLines = 1
                                            )
                                            Text(item.content, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { viewModel.summarizeKnowledgeItem(item) }) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = "Summarize item", tint = JarvisAmber)
                                        }
                                        IconButton(onClick = {
                                            viewModel.exportTextAssetAndShare(
                                                "${item.title}.md",
                                                "text/markdown",
                                                "# ${item.title}\nFolder: ${item.folder}\nTags: ${item.tags}\n\n${item.content}"
                                            )
                                        }) {
                                            Icon(Icons.Default.Share, contentDescription = "Export item", tint = JarvisEmerald)
                                        }
                                        IconButton(onClick = {
                                            if (selectedItem?.id == item.id) selectedItem = null
                                            viewModel.deleteKnowledgeItem(item)
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete item", tint = UltronCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun AssistantQaPane(modifier: Modifier) {
                Column(
                    modifier = modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ASK YOUR KNOWLEDGE BASE (CITED AI Q&A)", style = MaterialTheme.typography.labelMedium, color = JarvisCyan, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = qaQuestion,
                                onValueChange = { qaQuestion = it },
                                placeholder = { Text("Ask a question across all saved documents...", color = JarvisTextMuted) },
                                modifier = Modifier.fillMaxWidth().testTag("kb_qa_input")
                            )
                            Button(
                                onClick = { viewModel.askKnowledgeBaseWithAi(qaQuestion) },
                                enabled = !aiBusy && qaQuestion.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("kb_qa_ask_btn")
                            ) {
                                if (aiBusy) {
                                    CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (aiBusy) "SEARCHING KNOWLEDGE..." else "ANSWER WITH CITATIONS")
                            }
                            if (aiOutput.isNotBlank()) {
                                Text(aiOutput, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                            }
                        }
                    }

                    selectedItem?.let { item ->
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                Text("Folder: ${item.folder} • Tags: ${item.tags.ifBlank { "none" }}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                if (item.summary.isNotBlank()) {
                                    Text("AI SUMMARY:\n${item.summary}", style = MaterialTheme.typography.bodySmall, color = JarvisEmerald)
                                }
                                Text(item.content, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LibraryListPane(Modifier.weight(1.1f).fillMaxHeight())
                    AssistantQaPane(Modifier.weight(0.9f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryListPane(Modifier.weight(1f).fillMaxWidth())
                    AssistantQaPane(Modifier.heightIn(max = 260.dp).fillMaxWidth())
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var folder by remember { mutableStateOf(if (selectedFolder == "All") "Personal" else selectedFolder) }
        var tags by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("ADD KNOWLEDGE ENTRY") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("kb_new_title"))
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder (Personal/Work/Study/Code/Research)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Knowledge Content") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("kb_new_body"))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addKnowledgeItem(folder, tags, title, body)
                    showAddDialog = false
                }) { Text("SAVE") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("CANCEL") }
            }
        )
    }
}
