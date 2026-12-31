package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.FileManagerEngine
import com.example.engine.FileSortMode
import com.example.engine.ManagedFileItem
import com.example.engine.PdfPreviewData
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FileManagerScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val vaultFiles by viewModel.vaultFiles.collectAsStateWithLifecycle()
    val safFiles by viewModel.safFiles.collectAsStateWithLifecycle()
    val safUri by viewModel.safFolderUri.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicateFiles.collectAsStateWithLifecycle()
    val fileHistory by viewModel.fileHistory.collectAsStateWithLifecycle()
    val aiSummary by viewModel.fileAiSummary.collectAsStateWithLifecycle()
    val busy by viewModel.fileBusy.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    var tabIndex by remember { mutableIntStateOf(0) } // 0=Files, 1=Duplicates, 2=Analytics, 3=History
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(FileSortMode.DATE_DESC) }

    var previewItem by remember { mutableStateOf<ManagedFileItem?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewPdf by remember { mutableStateOf<PdfPreviewData?>(null) }
    var previewText by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ManagedFileItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ManagedFileItem?>(null) }

    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.importFilesToVault(uris)
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) viewModel.loadSafTree(treeUri)
    }

    val allFiles = remember(vaultFiles, safFiles) { vaultFiles + safFiles }
    val filteredFiles = remember(allFiles, searchQuery, sortMode) {
        FileManagerEngine.sortAndFilterFiles(allFiles, searchQuery, sortMode)
    }
    val categoryStats = remember(allFiles) { FileManagerEngine.computeCategoryStats(allFiles) }

    fun openPreview(item: ManagedFileItem) {
        viewModel.selectManagedFile(item)
        previewItem = item
        previewBitmap = null
        previewPdf = null
        previewText = ""
        scope.launch {
            when (item.category) {
                "IMAGE" -> previewBitmap = withContext(Dispatchers.IO) { viewModel.fileEngine.decodeImagePreview(item) }
                "PDF" -> previewPdf = withContext(Dispatchers.IO) { viewModel.fileEngine.renderPdfPage(item, 0).getOrNull() }
                "TEXT", "DOCUMENT" -> previewText = withContext(Dispatchers.IO) { viewModel.fileEngine.readTextPreview(item) }
                else -> previewText = "Binary media (${item.mimeType}, ${FileManagerEngine.formatBytes(item.sizeBytes)}). Tap Share to open in external player."
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp
        val compactHeight = maxHeight < 520.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "File Core",
                subtitle = "Play-compliant SAF browser, Vault, PDF & duplicates",
                onBack = onBack,
                trailing = {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = JarvisCyan, strokeWidth = 2.dp)
                    }
                }
            )

            // Source import / SAF folder bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { importPicker.launch(arrayOf("*/*")) }
                        .testTag("file_import_vault_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.FileOpen, null, tint = JarvisArcWhite, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("IMPORT TO VAULT", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { folderPicker.launch(null) }
                        .testTag("file_open_saf_folder_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.CreateNewFolder, null, tint = JarvisIce, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (safUri == null) "LINK FOLDER (SAF)" else "CHANGE FOLDER", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }

            Spacer(Modifier.height(if (compactHeight) 6.dp else 8.dp))

            // Tabs (>= 48.dp)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "DUAL PANE",
                    "FILES (${allFiles.size})",
                    "DUPES (${duplicates.size})",
                    "STATS",
                    "HISTORY"
                ).forEachIndexed { idx, label ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                tabIndex = idx
                                if (idx == 2) viewModel.scanForDuplicates()
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tabIndex == idx) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (tabIndex == idx) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (tabIndex == idx) JarvisArcWhite else JarvisTextSecondary, maxLines = 1)
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compactHeight) 6.dp else 8.dp))

            when (tabIndex) {
                0 -> {
                    com.example.ui.components.UltronDualPaneExplorer(
                        viewModel = viewModel,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
                1 -> {
                    if (wideLandscape) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                                placeholder = { Text("Search: large pdf, image...", color = JarvisTextMuted) },
                                singleLine = true,
                                modifier = Modifier.weight(0.45f).testTag("file_search_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = JarvisCyan,
                                    unfocusedBorderColor = JarvisBorderSubtle,
                                    focusedTextColor = JarvisArcWhite,
                                    unfocusedTextColor = JarvisTextPrimary
                                )
                            )
                            Row(
                                modifier = Modifier
                                    .weight(0.55f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FileSortMode.entries.forEach { mode ->
                                    val active = sortMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clickable { sortMode = mode },
                                        shape = RoundedCornerShape(50),
                                        color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                            Text(mode.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                            placeholder = { Text("Natural search: e.g. large pdf, image, report...", color = JarvisTextMuted) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("file_search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisCyan,
                                unfocusedBorderColor = JarvisBorderSubtle,
                                focusedTextColor = JarvisArcWhite,
                                unfocusedTextColor = JarvisTextPrimary
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FileSortMode.entries.forEach { mode ->
                                val active = sortMode == mode
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { sortMode = mode },
                                    shape = RoundedCornerShape(50),
                                    color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                        Text("SORT: ${mode.label.uppercase()}", style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    if (filteredFiles.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                            Text(
                                "No files match. Import files into ULTRON Vault or link a device folder via Storage Access Framework (zero broad storage permissions required).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisTextSecondary
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            gridItems(filteredFiles, key = { it.id }) { item ->
                                FileItemCard(
                                    item = item,
                                    onPreview = { openPreview(item) },
                                    onSummarize = {
                                        openPreview(item)
                                        viewModel.summarizeFileWithAi(item)
                                    },
                                    onCopy = {
                                        viewModel.selectManagedFile(item)
                                        viewModel.copyFileToVault(item)
                                    },
                                    onRename = {
                                        viewModel.selectManagedFile(item)
                                        renameTarget = item
                                        renameInput = item.name
                                    },
                                    onShare = {
                                        viewModel.selectManagedFile(item)
                                        viewModel.shareManagedFile(item)
                                    },
                                    onDelete = {
                                        viewModel.selectManagedFile(item)
                                        deleteTarget = item
                                    }
                                )
                            }
                        }
                    }
                }
                2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.scanForDuplicates() },
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, JarvisAmber)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FindReplace, null, tint = JarvisAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SCAN SHA-256 DUPLICATES", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                            }
                        }
                    }
                    if (duplicates.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                            Text("No identical SHA-256 duplicate files detected across Vault and linked SAF folder.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            items(duplicates, key = { it.sha256 }) { grp ->
                                HudGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = JarvisAmber.copy(alpha = 0.5f)) {
                                    Text(
                                        "${grp.items.size} IDENTICAL COPIES • ${FileManagerEngine.formatBytes(grp.sizeBytes)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = JarvisAmber
                                    )
                                    Text("SHA-256: ${grp.sha256.take(18)}...", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                    Spacer(Modifier.height(6.dp))
                                    grp.items.forEach { dup ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(dup.name, style = MaterialTheme.typography.bodyMedium, color = JarvisArcWhite, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            IconButton(onClick = {
                                                viewModel.selectManagedFile(dup)
                                                deleteTarget = dup
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete duplicate", tint = JarvisCoral)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    val totalBytes = allFiles.sumOf { it.sizeBytes }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("MANAGED WORKSPACE STORAGE", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                            Spacer(Modifier.height(4.dp))
                            Text("${allFiles.size} files indexed • ${FileManagerEngine.formatBytes(totalBytes)}", style = MaterialTheme.typography.titleLarge, color = JarvisArcWhite)
                        }
                        if (wideLandscape) {
                            categoryStats.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { st ->
                                        HudGlassCard(modifier = Modifier.weight(1f)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(st.category, style = MaterialTheme.typography.labelLarge, color = JarvisIce)
                                                Text("${st.count} • ${FileManagerEngine.formatBytes(st.totalBytes)}", style = MaterialTheme.typography.bodyMedium, color = JarvisEmerald)
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            categoryStats.forEach { st ->
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(st.category, style = MaterialTheme.typography.labelLarge, color = JarvisIce)
                                        Text("${st.count} files • ${FileManagerEngine.formatBytes(st.totalBytes)}", style = MaterialTheme.typography.bodyMedium, color = JarvisEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                    if (fileHistory.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                            Text("No file activity recorded yet.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            gridItems(fileHistory, key = { it.id }) { h ->
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(h.action, style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                        Text(fmt.format(Date(h.timestamp)), style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                    }
                                    Text(h.displayName, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                    Text(FileManagerEngine.formatBytes(h.sizeBytes), style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                                    if (h.summary.isNotBlank()) {
                                        Text(h.summary, style = MaterialTheme.typography.bodyMedium, color = JarvisEmerald, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Preview Modal (Image, PDF via PdfRenderer, or Text + Gemini Summary)
    previewItem?.let { item ->
        AlertDialog(
            onDismissRequest = { previewItem = null },
            title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${item.category} • ${FileManagerEngine.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    previewPdf?.let { pdf ->
                        Image(
                            bitmap = pdf.pageBitmap.asImageBitmap(),
                            contentDescription = "PDF Page ${pdf.currentPageIndex + 1}",
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                            contentScale = ContentScale.Fit
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                enabled = pdf.currentPageIndex > 0,
                                onClick = {
                                    scope.launch {
                                        previewPdf = withContext(Dispatchers.IO) {
                                            viewModel.fileEngine.renderPdfPage(item, pdf.currentPageIndex - 1).getOrNull()
                                        } ?: pdf
                                    }
                                }
                            ) { Text("PREV") }
                            Text("Page ${pdf.currentPageIndex + 1} / ${pdf.pageCount}", style = MaterialTheme.typography.labelSmall)
                            TextButton(
                                enabled = pdf.currentPageIndex + 1 < pdf.pageCount,
                                onClick = {
                                    scope.launch {
                                        previewPdf = withContext(Dispatchers.IO) {
                                            viewModel.fileEngine.renderPdfPage(item, pdf.currentPageIndex + 1).getOrNull()
                                        } ?: pdf
                                    }
                                }
                            ) { Text("NEXT") }
                        }
                    }
                    if (previewText.isNotBlank()) {
                        Text(previewText, style = MaterialTheme.typography.bodySmall, color = JarvisTextPrimary)
                    }
                    if (aiSummary.isNotBlank()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = JarvisEmerald) {
                            Text("AI SUMMARY", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                            Text(aiSummary, style = MaterialTheme.typography.bodyMedium, color = JarvisArcWhite)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.summarizeFileWithAi(item) }) {
                    Text("AI SUMMARIZE", color = JarvisEmerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { previewItem = null }) { Text("CLOSE") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Vault File") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New Filename") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameVaultFile(target, renameInput)
                    renameTarget = null
                }) { Text("RENAME", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("CANCEL") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Confirm File Deletion") },
            text = { Text("Permanently delete '${target.name}' (${FileManagerEngine.formatBytes(target.sizeBytes)})? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteManagedFile(target)
                    deleteTarget = null
                }) { Text("DELETE", color = JarvisCoral) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("CANCEL") } }
        )
    }
}

@Composable
private fun FileItemCard(
    item: ManagedFileItem,
    onPreview: () -> Unit,
    onSummarize: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when (item.category) {
        "IMAGE" -> Icons.Default.Image
        "PDF" -> Icons.Default.PictureAsPdf
        "VIDEO" -> Icons.Default.VideoFile
        "AUDIO" -> Icons.Default.AudioFile
        "TEXT" -> Icons.Default.Description
        else -> Icons.Default.FolderOpen
    }
    HudGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = item.category, tint = JarvisCyan, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${if (item.isInVault) "VAULT" else "SAF"} • ${item.category} • ${FileManagerEngine.formatBytes(item.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextSecondary
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onSummarize) {
                Icon(Icons.Default.SmartToy, contentDescription = "AI Summarize", tint = JarvisEmerald)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy to Vault", tint = JarvisIce)
            }
            if (item.isInVault) {
                IconButton(onClick = onRename) {
                    Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename", tint = JarvisCyan)
                }
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Share file", tint = JarvisIce)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete file", tint = JarvisCoral)
            }
        }
    }
}
