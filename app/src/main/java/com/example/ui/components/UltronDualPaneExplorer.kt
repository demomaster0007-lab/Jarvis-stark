package com.example.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.FileManagerEngine
import com.example.engine.ManagedFileItem
import com.example.engine.SafRootEntry
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisTitanium
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed class ExplorerLocation {
    abstract val label: String

    data class Vault(val dir: File) : ExplorerLocation() {
        override val label: String get() = dir.name.ifBlank { "Vault" }
    }

    data class Saf(val root: SafRootEntry, val docId: String?) : ExplorerLocation() {
        override val label: String get() = root.label
    }
}

private class ExplorerPaneState(initialLocation: ExplorerLocation) {
    var location by mutableStateOf<ExplorerLocation>(initialLocation)
    var items by mutableStateOf<List<ManagedFileItem>>(emptyList())
    var loading by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var selectedIds by mutableStateOf<Set<String>>(emptySet())
    val backStack = mutableStateListOf<ExplorerLocation>()
    val forwardStack = mutableStateListOf<ExplorerLocation>()
    var refreshTick by mutableIntStateOf(0)

    fun navigateTo(next: ExplorerLocation) {
        if (next == location) return
        backStack.add(location)
        forwardStack.clear()
        location = next
        selectedIds = emptySet()
    }

    fun goBack(): Boolean {
        if (backStack.isEmpty()) return false
        forwardStack.add(location)
        location = backStack.removeAt(backStack.lastIndex)
        selectedIds = emptySet()
        return true
    }

    fun goForward(): Boolean {
        if (forwardStack.isEmpty()) return false
        backStack.add(location)
        location = forwardStack.removeAt(forwardStack.lastIndex)
        selectedIds = emptySet()
        return true
    }

    fun refresh() {
        refreshTick++
        selectedIds = emptySet()
    }
}

@Composable
fun UltronDualPaneExplorer(
    viewModel: JarvisViewModel,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val scope = rememberCoroutineScope()
    val safRoots by viewModel.safRoots.collectAsStateWithLifecycle()
    val storageVolumes by viewModel.storageVolumes.collectAsStateWithLifecycle()
    val vaultFiles by viewModel.vaultFiles.collectAsStateWithLifecycle()

    val leftPane = remember { ExplorerPaneState(ExplorerLocation.Vault(viewModel.fileEngine.vaultDir)) }
    val rightPane = remember { ExplorerPaneState(ExplorerLocation.Vault(viewModel.fileEngine.vaultDir)) }
    var activePaneIndex by remember { mutableIntStateOf(0) } // 0 = left, 1 = right
    var narrowTabIndex by remember { mutableIntStateOf(0) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ManagedFileItem?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showZipDialog by remember { mutableStateOf(false) }
    var zipNameText by remember { mutableStateOf("ultron_archive.zip") }
    var showVolumesDialog by remember { mutableStateOf(false) }
    var propsTarget by remember { mutableStateOf<ManagedFileItem?>(null) }
    var propsMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var propsLoading by remember { mutableStateOf(false) }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val label = uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?.ifBlank { "External Folder" } ?: "External Folder"
            viewModel.addSafRoot(uri, label)
            val targetPane = if (activePaneIndex == 0) leftPane else rightPane
            targetPane.navigateTo(
                ExplorerLocation.Saf(SafRootEntry(uri.toString(), label), docId = null)
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageVolumes()
    }

    LaunchedEffect(leftPane.location, leftPane.refreshTick, vaultFiles.size) {
        leftPane.loading = true
        leftPane.items = when (val loc = leftPane.location) {
            is ExplorerLocation.Vault -> viewModel.fileEngine.listVaultDirectory(loc.dir)
            is ExplorerLocation.Saf -> viewModel.fileEngine.listSafDirectory(
                Uri.parse(loc.root.uriString),
                parentDocId = loc.docId,
                includeDirectories = true
            )
        }
        leftPane.loading = false
    }

    LaunchedEffect(rightPane.location, rightPane.refreshTick, vaultFiles.size) {
        rightPane.loading = true
        rightPane.items = when (val loc = rightPane.location) {
            is ExplorerLocation.Vault -> viewModel.fileEngine.listVaultDirectory(loc.dir)
            is ExplorerLocation.Saf -> viewModel.fileEngine.listSafDirectory(
                Uri.parse(loc.root.uriString),
                parentDocId = loc.docId,
                includeDirectories = true
            )
        }
        rightPane.loading = false
    }

    val activePane = if (activePaneIndex == 0) leftPane else rightPane
    val otherPane = if (activePaneIndex == 0) rightPane else leftPane
    val selectedItems = remember(activePane.items, activePane.selectedIds) {
        activePane.items.filter { it.id in activePane.selectedIds }
    }

    fun copyOrMoveSelection(isMove: Boolean) {
        if (selectedItems.isEmpty()) {
            viewModel.showBanner("Select one or more files first.")
            return
        }
        val destLoc = otherPane.location
        val destVaultDir = (destLoc as? ExplorerLocation.Vault)?.dir
        val destSafUri = (destLoc as? ExplorerLocation.Saf)?.let { Uri.parse(it.root.uriString) }
        val destSafDocId = (destLoc as? ExplorerLocation.Saf)?.docId
        selectedItems.filter { !it.isDirectory }.forEach { item ->
            if (isMove) {
                viewModel.moveFileToDest(item, destVaultDir, destSafUri, destSafDocId)
            } else {
                viewModel.copyFileToDest(item, destVaultDir, destSafUri, destSafDocId)
            }
        }
        if (selectedItems.any { it.isDirectory }) {
            viewModel.showBanner("Directories can be bundled using ZIP archive.")
        }
        activePane.refresh()
        otherPane.refresh()
    }

    fun openProperties(item: ManagedFileItem) {
        propsTarget = item
        propsLoading = true
        propsMap = emptyMap()
        scope.launch {
            propsMap = viewModel.fileEngine.inspectProperties(item)
            propsLoading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Unified Toolbar
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ExplorerToolbarButton(
                    icon = Icons.Default.FolderOpen,
                    label = "Link SAF",
                    testTag = "explorer_link_saf",
                    onClick = { safTreeLauncher.launch(null) }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.CreateNewFolder,
                    label = "New Folder",
                    testTag = "explorer_new_folder",
                    onClick = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy →",
                    enabled = selectedItems.any { !it.isDirectory },
                    testTag = "explorer_copy_other",
                    onClick = { copyOrMoveSelection(isMove = false) }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.DriveFileMove,
                    label = "Move →",
                    enabled = selectedItems.any { !it.isDirectory },
                    testTag = "explorer_move_other",
                    onClick = { copyOrMoveSelection(isMove = true) }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.Archive,
                    label = "ZIP",
                    enabled = selectedItems.isNotEmpty(),
                    testTag = "explorer_create_zip",
                    onClick = {
                        zipNameText = "ultron_bundle_${System.currentTimeMillis() % 1000}.zip"
                        showZipDialog = true
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.Unarchive,
                    label = "Extract",
                    enabled = selectedItems.size == 1 && selectedItems.first().category == "ZIP",
                    testTag = "explorer_extract_zip",
                    onClick = {
                        val zipItem = selectedItems.firstOrNull() ?: return@ExplorerToolbarButton
                        val targetDir = (activePane.location as? ExplorerLocation.Vault)?.dir
                            ?: viewModel.fileEngine.vaultDir
                        viewModel.extractZipToVault(zipItem, "", targetDir)
                        activePane.refresh()
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.DriveFileRenameOutline,
                    label = "Rename",
                    enabled = selectedItems.size == 1,
                    testTag = "explorer_rename",
                    onClick = {
                        val item = selectedItems.firstOrNull() ?: return@ExplorerToolbarButton
                        renameTarget = item
                        renameText = item.name
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.Info,
                    label = "Props",
                    enabled = selectedItems.size == 1,
                    testTag = "explorer_properties",
                    onClick = {
                        selectedItems.firstOrNull()?.let(::openProperties)
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.Share,
                    label = "Share",
                    enabled = selectedItems.size == 1 && !selectedItems.first().isDirectory,
                    testTag = "explorer_share",
                    onClick = {
                        selectedItems.firstOrNull()?.let { viewModel.fileEngine.shareFile(it) }
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.Delete,
                    label = "Delete",
                    enabled = selectedItems.isNotEmpty(),
                    tint = UltronCrimson,
                    testTag = "explorer_delete",
                    onClick = {
                        selectedItems.firstOrNull()?.let {
                            viewModel.requestDeleteFileConfirmation(it)
                        }
                    }
                )
                ExplorerToolbarButton(
                    icon = Icons.Default.Storage,
                    label = "Volumes",
                    testTag = "explorer_volumes",
                    onClick = {
                        viewModel.refreshStorageVolumes()
                        showVolumesDialog = true
                    }
                )
            }
        }

        // Responsive Dual-Pane or Tabbed Narrow Layout
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExplorerPaneView(
                        paneIndex = 0,
                        paneLabel = "PANE A",
                        state = leftPane,
                        isActive = activePaneIndex == 0,
                        safRoots = safRoots,
                        vaultRoot = viewModel.fileEngine.vaultDir,
                        onFocus = { activePaneIndex = 0 },
                        onOpenProperties = ::openProperties,
                        onRequestRename = { item ->
                            renameTarget = item
                            renameText = item.name
                        },
                        onRequestDelete = { viewModel.requestDeleteFileConfirmation(it) },
                        onExtractZip = { zipItem ->
                            val targetDir = (leftPane.location as? ExplorerLocation.Vault)?.dir
                                ?: viewModel.fileEngine.vaultDir
                            viewModel.extractZipToVault(zipItem, "", targetDir)
                            leftPane.refresh()
                        },
                        onShare = { viewModel.fileEngine.shareFile(it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    ExplorerPaneView(
                        paneIndex = 1,
                        paneLabel = "PANE B",
                        state = rightPane,
                        isActive = activePaneIndex == 1,
                        safRoots = safRoots,
                        vaultRoot = viewModel.fileEngine.vaultDir,
                        onFocus = { activePaneIndex = 1 },
                        onOpenProperties = ::openProperties,
                        onRequestRename = { item ->
                            renameTarget = item
                            renameText = item.name
                        },
                        onRequestDelete = { viewModel.requestDeleteFileConfirmation(it) },
                        onExtractZip = { zipItem ->
                            val targetDir = (rightPane.location as? ExplorerLocation.Vault)?.dir
                                ?: viewModel.fileEngine.vaultDir
                            viewModel.extractZipToVault(zipItem, "", targetDir)
                            rightPane.refresh()
                        },
                        onShare = { viewModel.fileEngine.shareFile(it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = narrowTabIndex == 0,
                            onClick = {
                                narrowTabIndex = 0
                                activePaneIndex = 0
                            },
                            label = { Text("Pane A (${leftPane.location.label})") },
                            modifier = Modifier.height(48.dp).testTag("explorer_tab_a")
                        )
                        FilterChip(
                            selected = narrowTabIndex == 1,
                            onClick = {
                                narrowTabIndex = 1
                                activePaneIndex = 1
                            },
                            label = { Text("Pane B (${rightPane.location.label})") },
                            modifier = Modifier.height(48.dp).testTag("explorer_tab_b")
                        )
                    }
                    val shown = if (narrowTabIndex == 0) leftPane else rightPane
                    ExplorerPaneView(
                        paneIndex = narrowTabIndex,
                        paneLabel = if (narrowTabIndex == 0) "PANE A" else "PANE B",
                        state = shown,
                        isActive = true,
                        safRoots = safRoots,
                        vaultRoot = viewModel.fileEngine.vaultDir,
                        onFocus = { activePaneIndex = narrowTabIndex },
                        onOpenProperties = ::openProperties,
                        onRequestRename = { item ->
                            renameTarget = item
                            renameText = item.name
                        },
                        onRequestDelete = { viewModel.requestDeleteFileConfirmation(it) },
                        onExtractZip = { zipItem ->
                            val targetDir = (shown.location as? ExplorerLocation.Vault)?.dir
                                ?: viewModel.fileEngine.vaultDir
                            viewModel.extractZipToVault(zipItem, "", targetDir)
                            shown.refresh()
                        },
                        onShare = { viewModel.fileEngine.shareFile(it) },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = JarvisTitanium,
            title = { Text("New Folder", color = JarvisTextPrimary) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("explorer_new_folder_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = tokens.border,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newFolderName.trim()
                        if (name.isNotBlank()) {
                            when (val loc = activePane.location) {
                                is ExplorerLocation.Vault -> viewModel.createVaultFolderInDir(name, loc.dir)
                                is ExplorerLocation.Saf -> viewModel.createSafFolderInTree(
                                    Uri.parse(loc.root.uriString),
                                    loc.docId,
                                    name
                                )
                            }
                            activePane.refresh()
                            showNewFolderDialog = false
                        }
                    },
                    modifier = Modifier.testTag("explorer_new_folder_confirm")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Rename Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = JarvisTitanium,
            title = { Text("Rename", color = JarvisTextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("explorer_rename_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = tokens.border,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            viewModel.renameManagedFileAnywhere(target, renameText.trim())
                            activePane.refresh()
                            otherPane.refresh()
                            renameTarget = null
                        }
                    },
                    modifier = Modifier.testTag("explorer_rename_confirm")
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Create ZIP Dialog
    if (showZipDialog) {
        AlertDialog(
            onDismissRequest = { showZipDialog = false },
            containerColor = JarvisTitanium,
            title = { Text("Create ZIP Archive", color = JarvisTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Archive ${selectedItems.size} selected item(s) into ULTRON Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                    OutlinedTextField(
                        value = zipNameText,
                        onValueChange = { zipNameText = it },
                        label = { Text("Archive name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("explorer_zip_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JarvisCyan,
                            unfocusedBorderColor = tokens.border,
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val destDir = (activePane.location as? ExplorerLocation.Vault)?.dir
                            ?: viewModel.fileEngine.vaultDir
                        viewModel.createZipFromSelection(selectedItems, zipNameText.trim(), destDir)
                        activePane.refresh()
                        showZipDialog = false
                    },
                    modifier = Modifier.testTag("explorer_zip_confirm")
                ) {
                    Text("Create ZIP")
                }
            },
            dismissButton = {
                TextButton(onClick = { showZipDialog = false }) { Text("Cancel") }
            }
        )
    }

    // File Properties Dialog
    propsTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { propsTarget = null },
            containerColor = JarvisTitanium,
            title = { Text("Properties: ${target.name}", color = JarvisTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                if (propsLoading) {
                    Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = JarvisCyan)
                    }
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        propsMap.forEach { (k, v) ->
                            Column {
                                Text(k.uppercase(), style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                Text(v, style = MaterialTheme.typography.bodySmall, color = JarvisTextPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { propsTarget = null }) { Text("Close") }
            }
        )
    }

    // Storage Volumes Dialog
    if (showVolumesDialog) {
        AlertDialog(
            onDismissRequest = { showVolumesDialog = false },
            containerColor = JarvisTitanium,
            title = { Text("Storage Volumes", color = JarvisTextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    storageVolumes.forEach { vol ->
                        val used = (vol.totalBytes - vol.availableBytes).coerceAtLeast(0L)
                        val ratio = if (vol.totalBytes > 0L) (used.toFloat() / vol.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisObsidian,
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${vol.label} ${if (vol.isRemovable) "(Removable)" else "(Internal)"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = JarvisTextPrimary
                                )
                                Text(
                                    "State: ${vol.state} • Free: ${FileManagerEngine.formatBytes(vol.availableBytes)} / ${FileManagerEngine.formatBytes(vol.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisTextSecondary
                                )
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = JarvisCyan,
                                    trackColor = tokens.surfaceElevated
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVolumesDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ExplorerToolbarButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    enabled: Boolean = true,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val resolvedTint = when {
        !enabled -> tokens.textMuted.copy(alpha = 0.45f)
        tint != null -> tint
        else -> tokens.primary
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) tokens.surfaceElevated else Color.Transparent,
        border = BorderStroke(1.dp, if (enabled) tokens.border else tokens.border.copy(alpha = 0.25f)),
        modifier = Modifier
            .height(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = resolvedTint, modifier = Modifier.size(16.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (enabled) tokens.textPrimary else tokens.textMuted
            )
        }
    }
}

@Composable
private fun ExplorerPaneView(
    paneIndex: Int,
    paneLabel: String,
    state: ExplorerPaneState,
    isActive: Boolean,
    safRoots: List<SafRootEntry>,
    vaultRoot: File,
    onFocus: () -> Unit,
    onOpenProperties: (ManagedFileItem) -> Unit,
    onRequestRename: (ManagedFileItem) -> Unit,
    onRequestDelete: (ManagedFileItem) -> Unit,
    onExtractZip: (ManagedFileItem) -> Unit,
    onShare: (ManagedFileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    var showRootMenu by remember { mutableStateOf(false) }

    val filtered = remember(state.items, state.searchQuery) {
        val q = state.searchQuery.trim()
        if (q.isBlank()) state.items else state.items.filter { it.name.contains(q, ignoreCase = true) }
    }

    Surface(
        modifier = modifier
            .clickable(onClick = onFocus)
            .testTag("explorer_pane_$paneIndex"),
        shape = RoundedCornerShape(12.dp),
        color = tokens.surface.copy(alpha = 0.9f),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) tokens.primary else tokens.border
        )
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Pane Header: Nav + Root picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { onFocus(); state.goBack() },
                    enabled = state.backStack.isNotEmpty()
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (state.backStack.isNotEmpty()) tokens.textPrimary else tokens.textMuted)
                }
                IconButton(
                    onClick = { onFocus(); state.goForward() },
                    enabled = state.forwardStack.isNotEmpty()
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", tint = if (state.forwardStack.isNotEmpty()) tokens.textPrimary else tokens.textMuted)
                }
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.surfaceElevated,
                        border = BorderStroke(1.dp, tokens.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onFocus(); showRootMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(paneLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = tokens.primary)
                                Text(state.location.label, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.Folder, contentDescription = "Switch root", tint = JarvisAmber, modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = showRootMenu, onDismissRequest = { showRootMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("ULTRON Vault (Internal)") },
                            onClick = {
                                state.navigateTo(ExplorerLocation.Vault(vaultRoot))
                                showRootMenu = false
                            }
                        )
                        safRoots.forEach { root ->
                            DropdownMenuItem(
                                text = { Text("SAF: ${root.label}") },
                                onClick = {
                                    state.navigateTo(ExplorerLocation.Saf(root, docId = null))
                                    showRootMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = { onFocus(); state.refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh pane", tint = tokens.primary)
                }
            }

            // Search box
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { onFocus(); state.searchQuery = it },
                placeholder = { Text("Filter files...", color = tokens.textMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = tokens.textMuted) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { state.searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear filter", tint = tokens.textMuted)
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("explorer_search_$paneIndex"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.primary,
                    unfocusedBorderColor = tokens.border,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary
                )
            )

            // File list
            if (state.loading) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.primary, modifier = Modifier.size(28.dp))
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(32.dp))
                        Text("Folder is empty", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isSelected = item.id in state.selectedIds
                        var showItemMenu by remember { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) tokens.primary.copy(alpha = 0.16f) else tokens.surfaceElevated.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) tokens.primary else tokens.border.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onFocus()
                                    if (item.isDirectory) {
                                        if (item.isInVault) {
                                            val f = File(Uri.parse(item.uriString).path ?: return@clickable)
                                            state.navigateTo(ExplorerLocation.Vault(f))
                                        } else {
                                            val loc = state.location as? ExplorerLocation.Saf ?: return@clickable
                                            val docId = item.id.removePrefix("saf:")
                                            state.navigateTo(ExplorerLocation.Saf(loc.root, docId = docId))
                                        }
                                    } else {
                                        state.selectedIds = if (isSelected) state.selectedIds - item.id else state.selectedIds + item.id
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        onFocus()
                                        state.selectedIds = if (isSelected) state.selectedIds - item.id else state.selectedIds + item.id
                                    }
                                ) {
                                    Icon(
                                        if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = if (isSelected) "Deselect" else "Select",
                                        tint = if (isSelected) tokens.primary else tokens.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Icon(
                                    imageVector = fileCategoryIcon(item.category),
                                    contentDescription = item.category,
                                    tint = fileCategoryColor(item.category),
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = if (item.isDirectory) {
                                        "${item.sizeBytes} item(s)"
                                    } else {
                                        val stamp = if (item.lastModified > 0L) {
                                            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(item.lastModified))
                                        } else ""
                                        "${FileManagerEngine.formatBytes(item.sizeBytes)} • $stamp"
                                    }
                                    Text(meta, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = tokens.textMuted)
                                }
                                Box {
                                    IconButton(onClick = { onFocus(); showItemMenu = true }) {
                                        Icon(Icons.Default.Info, contentDescription = "Item actions", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(expanded = showItemMenu, onDismissRequest = { showItemMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Properties") },
                                            onClick = { showItemMenu = false; onOpenProperties(item) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            onClick = { showItemMenu = false; onRequestRename(item) }
                                        )
                                        if (item.category == "ZIP") {
                                            DropdownMenuItem(
                                                text = { Text("Extract Here") },
                                                onClick = { showItemMenu = false; onExtractZip(item) }
                                            )
                                        }
                                        if (!item.isDirectory) {
                                            DropdownMenuItem(
                                                text = { Text("Share") },
                                                onClick = { showItemMenu = false; onShare(item) }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = UltronCrimson) },
                                            onClick = { showItemMenu = false; onRequestDelete(item) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = tokens.border.copy(alpha = 0.4f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${filtered.size} items • ${state.selectedIds.size} selected",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tokens.textMuted
                )
                Text(
                    if (state.location is ExplorerLocation.Vault) "Vault" else "SAF",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tokens.primary
                )
            }
        }
    }
}

private fun fileCategoryIcon(category: String): ImageVector = when (category) {
    "FOLDER" -> Icons.Default.Folder
    "ZIP" -> Icons.Default.FolderZip
    "IMAGE" -> Icons.Default.Image
    "PDF" -> Icons.Default.PictureAsPdf
    "VIDEO" -> Icons.Default.VideoFile
    "AUDIO" -> Icons.Default.AudioFile
    "TEXT" -> Icons.Default.Description
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
}

private fun fileCategoryColor(category: String): Color = when (category) {
    "FOLDER" -> JarvisAmber
    "ZIP" -> JarvisEmerald
    "IMAGE" -> JarvisCyan
    "PDF" -> UltronCrimson
    "VIDEO" -> Color(0xFFFF6E40)
    "AUDIO" -> Color(0xFFB388FF)
    "TEXT" -> JarvisTextPrimary
    else -> JarvisTextSecondary
}
