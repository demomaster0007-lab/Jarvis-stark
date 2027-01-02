package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.ResearchEntryEntity
import com.example.engine.BrowserWebCommand
import com.example.engine.ImageSearchHit
import com.example.engine.ResultSortMode
import com.example.engine.SearchIntentType
import com.example.engine.UltronFloatingWindowType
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
fun UniversalSearchWindowBody(
    viewModel: JarvisViewModel,
    onOpenFilesRoute: () -> Unit
) {
    val bundle by viewModel.searchBundle.collectAsStateWithLifecycle()
    val busy by viewModel.searchBusy.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val researchEntries by viewModel.researchEntries.collectAsStateWithLifecycle()
    val researchBusy by viewModel.researchBusy.collectAsStateWithLifecycle()
    val researchCompareText by viewModel.researchCompareText.collectAsStateWithLifecycle()

    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val localTracks by viewModel.localMediaTracks.collectAsStateWithLifecycle()
    val vaultFiles by viewModel.vaultFiles.collectAsStateWithLifecycle()
    val safFiles by viewModel.safFiles.collectAsStateWithLifecycle()
    val windowsMap by viewModel.floatingWindows.collectAsStateWithLifecycle()

    var queryText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf<SearchIntentType?>(null) }
    var sortMode by remember { mutableStateOf(ResultSortMode.RELEVANCE) }
    var showHistory by remember { mutableStateOf(false) }
    var showResearchHub by remember { mutableStateOf(false) }
    var compareA by remember { mutableStateOf<ResearchEntryEntity?>(null) }
    var previewImage by remember { mutableStateOf<ImageSearchHit?>(null) }

    val qTrim = queryText.trim()
    val qLower = qTrim.lowercase()

    val instantApps = remember(qLower, installedApps) {
        if (qLower.isBlank()) emptyList()
        else installedApps.filter {
            it.label.lowercase().contains(qLower) || it.packageName.lowercase().contains(qLower)
        }.sortedByDescending { it.label.lowercase().startsWith(qLower) }.take(5)
    }
    val instantWindows = remember(qLower, windowsMap) {
        if (qLower.isBlank()) emptyList()
        else windowsMap.values.filter { it.isOpen && it.title.lowercase().contains(qLower) }.take(4)
    }
    val instantTracks = remember(qLower, localTracks) {
        if (qLower.isBlank()) emptyList()
        else localTracks.filter {
            it.title.lowercase().contains(qLower) || it.artist.lowercase().contains(qLower)
        }.take(5)
    }
    val instantFiles = remember(qLower, vaultFiles, safFiles) {
        if (qLower.isBlank()) emptyList()
        else (vaultFiles + safFiles).filter { it.name.lowercase().contains(qLower) }.take(5)
    }
    val settingsShortcuts = remember(qLower) {
        val all = listOf(
            "Wi-Fi Settings" to android.provider.Settings.ACTION_WIFI_SETTINGS,
            "Bluetooth Settings" to android.provider.Settings.ACTION_BLUETOOTH_SETTINGS,
            "Display & Brightness" to android.provider.Settings.ACTION_DISPLAY_SETTINGS,
            "Sound & Volume" to android.provider.Settings.ACTION_SOUND_SETTINGS,
            "Battery & Power" to android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS,
            "Accessibility Settings" to android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS,
            "Application Settings" to android.provider.Settings.ACTION_APPLICATION_SETTINGS
        )
        if (qLower.isBlank()) emptyList()
        else all.filter { it.first.lowercase().contains(qLower) }.take(3)
    }
    val hasInstantMatches = instantApps.isNotEmpty() || instantWindows.isNotEmpty() ||
        instantTracks.isNotEmpty() || instantFiles.isNotEmpty() || settingsShortcuts.isNotEmpty()

    fun triggerSearchOrLaunch() {
        if (qTrim.isBlank()) return
        showHistory = false
        showResearchHub = false
        val exactApp = instantApps.firstOrNull { it.label.equals(qTrim, ignoreCase = true) }
            ?: if (selectedTab == null && instantApps.size == 1 && instantTracks.isEmpty() && instantFiles.isEmpty()) instantApps.first() else null
        if (exactApp != null) {
            viewModel.appLauncher.launchPackage(exactApp.packageName)
            viewModel.showBanner("Launched ${exactApp.label}")
            return
        }
        viewModel.runUniversalSearch(qTrim, forcedIntent = selectedTab, speakSummary = false, sortMode = sortMode)
    }

    LaunchedEffect(bundle?.rawQuery) {
        bundle?.cleanQuery?.let { if (queryText.isBlank()) queryText = it }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = queryText,
                onValueChange = { queryText = it; showHistory = false },
                placeholder = { Text("Search apps (Chrome), MP3, notes, messages, web...", color = JarvisTextMuted) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("universal_search_input"),
                trailingIcon = {
                    if (queryText.isNotEmpty()) {
                        IconButton(
                            onClick = { queryText = "" },
                            modifier = Modifier.testTag("universal_search_clear_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = JarvisTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { triggerSearchOrLaunch() })
            )
            IconButton(
                onClick = { viewModel.startVoiceInput() },
                modifier = Modifier.testTag("universal_search_voice_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Voice search", tint = JarvisEmerald)
            }
            IconButton(
                onClick = { triggerSearchOrLaunch() },
                modifier = Modifier.testTag("universal_search_submit_btn")
            ) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Search, contentDescription = "Execute search", tint = JarvisCyan)
            }
            IconButton(
                onClick = { showResearchHub = !showResearchHub; showHistory = false },
                modifier = Modifier.testTag("universal_search_research_btn")
            ) {
                Icon(Icons.Default.Science, contentDescription = "Research Hub", tint = if (showResearchHub) JarvisEmerald else JarvisCyan)
            }
            IconButton(
                onClick = { showHistory = !showHistory; showResearchHub = false },
                modifier = Modifier.testTag("universal_search_history_btn")
            ) {
                Icon(Icons.Default.History, contentDescription = "Search history", tint = if (showHistory) JarvisAmber else JarvisIce)
            }
        }

        // Intent Filter Chips + Sort Mode Toggle
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SelectableStudioChip(
                label = "Sort: ${sortMode.label}",
                selected = sortMode == ResultSortMode.NEWEST,
                modifier = Modifier.testTag("search_sort_chip")
            ) {
                sortMode = if (sortMode == ResultSortMode.RELEVANCE) ResultSortMode.NEWEST else ResultSortMode.RELEVANCE
                if (qTrim.isNotBlank()) viewModel.runUniversalSearch(qTrim, forcedIntent = selectedTab, sortMode = sortMode)
            }
            SelectableStudioChip(label = "Auto", selected = !showHistory && !showResearchHub && selectedTab == null) {
                showHistory = false; showResearchHub = false; selectedTab = null
                if (qTrim.isNotBlank()) viewModel.runUniversalSearch(qTrim, forcedIntent = null, sortMode = sortMode)
            }
            SearchIntentType.entries.forEach { intent ->
                SelectableStudioChip(
                    label = intent.label,
                    selected = !showHistory && !showResearchHub && (selectedTab == intent || (selectedTab == null && bundle?.intent == intent))
                ) {
                    showHistory = false; showResearchHub = false
                    selectedTab = intent
                    if (qTrim.isNotBlank()) viewModel.runUniversalSearch(qTrim, forcedIntent = intent, sortMode = sortMode)
                }
            }
        }

        // Instant Local Desktop Suggestions (Apps, Open Windows, Local MP3/Video, Files, Settings)
        if (!showHistory && !showResearchHub && qTrim.isNotBlank() && hasInstantMatches) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderBright.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().testTag("instant_search_suggestions")
            ) {
                Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("INSTANT MATCHES (TAP TO LAUNCH)", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                    instantApps.forEach { app ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisCyan.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    viewModel.appLauncher.launchPackage(app.packageName)
                                    viewModel.showBanner("Launched ${app.label}")
                                }
                                .testTag("instant_app_${app.packageName}")
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Apps, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = JarvisArcWhite, maxLines = 1)
                                    Text("App • ${app.packageName}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("OPEN", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                            }
                        }
                    }
                    instantWindows.forEach { win ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle),
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                viewModel.focusFloatingWindow(win.type)
                            }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = JarvisAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("${win.title} (${if (win.isMinimized) "Minimized" else "Open"})", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, modifier = Modifier.weight(1f), maxLines = 1)
                                Text("FOCUS", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                            }
                        }
                    }
                    instantTracks.forEach { track ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle),
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                viewModel.openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
                                viewModel.playTrack(track, localTracks)
                            }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = JarvisEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("${track.title} — ${track.artist}", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("PLAY", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                            }
                        }
                    }
                    instantFiles.forEach { file ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle),
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                viewModel.selectManagedFile(file)
                                onOpenFilesRoute()
                            }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = JarvisIce, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(file.name, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("FILE", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                            }
                        }
                    }
                    settingsShortcuts.forEach { (label, action) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle),
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                viewModel.appLauncher.openSystemSettings(action)
                            }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Public, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(label, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, modifier = Modifier.weight(1f))
                                Text("OPEN", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                            }
                        }
                    }
                }
            }
        }

        if (showResearchHub) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RESEARCH HUB (${researchEntries.size})", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                if (researchBusy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            if (compareA != null) {
                Text(
                    "Comparing against: ${compareA?.topic} (tap COMPARE on another entry)",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisAmber
                )
            }
            if (researchCompareText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, JarvisBorderBright),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(researchCompareText, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, modifier = Modifier.padding(8.dp))
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (researchEntries.isEmpty()) {
                    item {
                        Text(
                            "Run a search and tap SAVE RESEARCH BRIEF to archive structured Facts, Inferences & Citations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary
                        )
                    }
                } else {
                    items(researchEntries, key = { it.id }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, if (compareA?.id == entry.id) JarvisAmber else JarvisBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(entry.topic, style = MaterialTheme.typography.titleSmall, color = JarvisArcWhite, modifier = Modifier.weight(1f))
                                    TextButton(onClick = {
                                        val first = compareA
                                        if (first == null || first.id == entry.id) compareA = entry
                                        else {
                                            viewModel.compareResearchEntries(first, entry)
                                            compareA = null
                                        }
                                    }) {
                                        Text(if (compareA?.id == entry.id) "SELECTED" else "COMPARE", color = JarvisCyan)
                                    }
                                    IconButton(onClick = { viewModel.deleteResearchEntry(entry) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete research", tint = UltronCrimson, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (entry.verifiedFacts.isNotBlank()) {
                                    Text("FACTS: ${entry.verifiedFacts}", style = MaterialTheme.typography.bodySmall, color = JarvisEmerald, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                }
                                if (entry.inferences.isNotBlank()) {
                                    Text("INFERENCES: ${entry.inferences}", style = MaterialTheme.typography.bodySmall, color = JarvisAmber, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                if (entry.citations.isNotBlank()) {
                                    Text("CITATIONS: ${entry.citations}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        } else if (showHistory) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RECENT SEARCH HISTORY", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                TextButton(onClick = { viewModel.clearSearchHistory() }) {
                    Text("CLEAR", color = UltronCrimson)
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(history, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle),
                        modifier = Modifier.fillMaxWidth().height(50.dp).clickable {
                            queryText = item.query
                            showHistory = false
                            val forced = runCatching { SearchIntentType.valueOf(item.intentKind) }.getOrNull()
                            viewModel.runUniversalSearch(item.query, forcedIntent = forced, sortMode = sortMode)
                        }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(item.query, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.intentKind} • ${item.summary}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            val active = bundle
            if (active == null) {
                Text(
                    "Ask ULTRON to search the internet, Wikipedia, videos, music, images, installed apps, notes, notifications, messages, or files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary
                )
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    viewModel.saveCurrentSearchToResearch()
                                    showResearchHub = true
                                }
                                .testTag("save_research_brief_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = JarvisEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SAVE RESEARCH BRIEF (FACTS / INFERENCES / CITATIONS)", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                            }
                        }
                    }

                    if (active.aiVoiceSummary.isNotBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, JarvisBorderBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("AI INTEL SUMMARY (${active.intent.label.uppercase()})", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                    Spacer(Modifier.height(2.dp))
                                    Text(active.aiVoiceSummary, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                }
                            }
                        }
                    }

                    if (active.noteHits.isNotEmpty()) {
                        item { Text("MATCHED NOTES & REMINDERS", style = MaterialTheme.typography.labelSmall, color = JarvisAmber) }
                        items(active.noteHits.take(4), key = { "note_${it.id}" }) { note ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("${note.kind} • ${note.title}", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                    if (note.details.isNotBlank()) {
                                        Text(note.details, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }

                    if (active.notificationHits.isNotEmpty()) {
                        item { Text("MATCHED NOTIFICATIONS", style = MaterialTheme.typography.labelSmall, color = JarvisIce) }
                        items(active.notificationHits.take(4), key = { "notif_${it.id}" }) { notif ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("${notif.appLabel} • ${notif.sender}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                    Text(notif.message, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 2)
                                }
                            }
                        }
                    }

                    if (active.messageHits.isNotEmpty()) {
                        item { Text("MATCHED CHAT HISTORY", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald) }
                        items(active.messageHits.take(4), key = { "msg_${it.id}" }) { msg ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${msg.role.uppercase()}: ${msg.content}", style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary, maxLines = 2, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }

                    active.wikiSummary?.let { wiki ->
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (wiki.url.isNotBlank()) viewModel.openInInternalBrowser(wiki.url)
                                }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("WIKIPEDIA • ${wiki.title}", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                    Text(wiki.summary, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (active.imageHits.isNotEmpty()) {
                        item {
                            Text("IMAGES (TAP TO PREVIEW)", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                            Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 90.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(active.imageHits, key = { it.fullUrl }) { img ->
                                        AsyncImage(
                                            model = img.thumbnailUrl,
                                            contentDescription = img.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .height(80.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { previewImage = img }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (active.videoHits.isNotEmpty()) {
                        item { Text("VIDEOS (TAP TO PLAY INSIDE ULTRON)", style = MaterialTheme.typography.labelSmall, color = JarvisCyan) }
                        items(active.videoHits.take(5), key = { it.id }) { vid ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().height(50.dp).clickable {
                                    viewModel.openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                                    viewModel.mediaManager.playVideoResult(vid, active.videoHits)
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play video", tint = JarvisEmerald, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(vid.title, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (active.musicHits.isNotEmpty()) {
                        item { Text("MUSIC RESULTS", style = MaterialTheme.typography.labelSmall, color = JarvisCyan) }
                        items(active.musicHits.take(5), key = { it.id + it.uriString }) { song ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                    viewModel.openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
                                    viewModel.playTrack(song, active.musicHits)
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${song.title} — ${song.artist}", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (active.fileHits.isNotEmpty()) {
                        item { Text("PHONE FILES", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald) }
                        items(active.fileHits.take(5), key = { it.id }) { file ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                    viewModel.selectManagedFile(file)
                                    onOpenFilesRoute()
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = JarvisEmerald, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${file.name} (${file.category})", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (active.appHits.isNotEmpty()) {
                        item { Text("INSTALLED APPS", style = MaterialTheme.typography.labelSmall, color = JarvisIce) }
                        items(active.appHits.take(4), key = { it.packageName }) { app ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                    viewModel.appLauncher.launchPackage(app.packageName)
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Apps, contentDescription = null, tint = JarvisIce, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(app.label, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                }
                            }
                        }
                    }

                    if (active.webHits.isNotEmpty()) {
                        item { Text("WEB RESULTS (OPENS IN ULTRON BROWSER)", style = MaterialTheme.typography.labelSmall, color = JarvisCyan) }
                        items(active.webHits, key = { it.url }) { hit ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle),
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.openInInternalBrowser(hit.url) }
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.Public, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(14.dp))
                                        Text(hit.domain, style = MaterialTheme.typography.labelSmall, color = JarvisCyan, maxLines = 1)
                                    }
                                    Text(hit.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (hit.snippet.isNotBlank()) {
                                        Text(hit.snippet, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewImage?.let { img ->
        AlertDialog(
            onDismissRequest = { previewImage = null },
            title = { Text(img.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                AsyncImage(
                    model = img.fullUrl,
                    contentDescription = img.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(210.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.openInInternalBrowser(img.sourcePageUrl)
                    previewImage = null
                }) { Text("OPEN PAGE") }
            },
            dismissButton = {
                TextButton(onClick = { previewImage = null }) { Text("CLOSE") }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebBrowserWindowBody(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val tabs by viewModel.browserTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeBrowserTabId.collectAsStateWithLifecycle()
    val bookmarks by viewModel.browserBookmarks.collectAsStateWithLifecycle()
    val history by viewModel.browserHistory.collectAsStateWithLifecycle()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var addressInput by remember(activeTab.id, activeTab.url) { mutableStateOf(activeTab.url) }
    var showVaultDrawer by remember { mutableStateOf(false) }

    val webViews = remember { mutableStateMapOf<String, WebView>() }

    fun getOrCreateWebView(tabId: String, initialUrl: String): WebView {
        return webViews.getOrPut(tabId) {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        viewModel.updateBrowserTabMeta(tabId, progress = newProgress, isLoading = newProgress < 100)
                    }
                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) viewModel.updateBrowserTabMeta(tabId, title = title)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        return false
                    }
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        viewModel.updateBrowserTabMeta(
                            tabId = tabId,
                            url = url,
                            isLoading = true,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                    override fun onPageFinished(view: WebView?, url: String?) {
                        val pageTitle = view?.title.orEmpty()
                        val pageUrl = url.orEmpty()
                        viewModel.updateBrowserTabMeta(
                            tabId = tabId,
                            title = pageTitle,
                            url = pageUrl,
                            isLoading = false,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                        viewModel.recordBrowserVisit(pageTitle, pageUrl)
                    }
                }
                setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                    viewModel.startBrowserDownload(url, userAgent, contentDisposition, mimeType)
                }
                loadUrl(initialUrl)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.browserCommands.collect { cmd ->
            when (cmd) {
                is BrowserWebCommand.LoadUrl -> {
                    val wv = webViews[cmd.tabId] ?: getOrCreateWebView(cmd.tabId, cmd.url)
                    wv.loadUrl(cmd.url)
                }
                is BrowserWebCommand.GoBack -> webViews[cmd.tabId]?.let { if (it.canGoBack()) it.goBack() }
                is BrowserWebCommand.GoForward -> webViews[cmd.tabId]?.let { if (it.canGoForward()) it.goForward() }
                is BrowserWebCommand.Reload -> webViews[cmd.tabId]?.reload()
                is BrowserWebCommand.StopLoading -> webViews[cmd.tabId]?.stopLoading()
                is BrowserWebCommand.ScrollBy -> webViews[cmd.tabId]?.scrollBy(0, cmd.deltaY)
            }
        }
    }

    LaunchedEffect(tabs) {
        val activeIds = tabs.map { it.id }.toSet()
        val stale = webViews.keys.filter { it !in activeIds }
        stale.forEach { id ->
            webViews.remove(id)?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.destroy()
                }
            }
            webViews.clear()
        }
    }

    val isBookmarked = bookmarks.any { it.url == activeTab.url }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Compact Multi-Tab Strip (34.dp)
        Row(
            modifier = Modifier.fillMaxWidth().height(34.dp).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEach { tab ->
                val selected = tab.id == activeTab.id
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (selected) JarvisBorderBright else JarvisBorderSubtle),
                    modifier = Modifier
                        .height(30.dp)
                        .clickable { viewModel.selectBrowserTab(tab.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, end = 2.dp)) {
                        Text(
                            tab.title.take(18),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) JarvisArcWhite else JarvisTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { viewModel.closeBrowserTab(tab.id) }) {
                            Icon(Icons.Default.Close, contentDescription = "Close tab", tint = JarvisTextMuted, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
            IconButton(onClick = { viewModel.addBrowserTab() }, modifier = Modifier.testTag("browser_new_tab_btn")) {
                Icon(Icons.Default.Add, contentDescription = "New browser tab", tint = JarvisEmerald, modifier = Modifier.size(18.dp))
            }
        }

        // Compact Toolbar + Omni Address Bar (46.dp)
        Row(
            modifier = Modifier.fillMaxWidth().height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { viewModel.sendBrowserCommand(BrowserWebCommand.GoBack(activeTab.id)) },
                enabled = activeTab.canGoBack
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (activeTab.canGoBack) JarvisArcWhite else JarvisTextMuted, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = { viewModel.sendBrowserCommand(BrowserWebCommand.GoForward(activeTab.id)) },
                enabled = activeTab.canGoForward
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", tint = if (activeTab.canGoForward) JarvisArcWhite else JarvisTextMuted, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = {
                if (activeTab.isLoading) viewModel.sendBrowserCommand(BrowserWebCommand.StopLoading(activeTab.id))
                else viewModel.sendBrowserCommand(BrowserWebCommand.Reload(activeTab.id))
            }) {
                Icon(if (activeTab.isLoading) Icons.Default.Close else Icons.Default.Refresh, contentDescription = "Reload or stop", tint = JarvisCyan, modifier = Modifier.size(16.dp))
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderSubtle),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)
                ) {
                    if (addressInput.isEmpty()) {
                        Text(
                            "Search or URL...",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = JarvisArcWhite),
                        cursorBrush = SolidColor(JarvisCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            if (addressInput.isNotBlank()) viewModel.openInInternalBrowser(addressInput)
                        }),
                        modifier = Modifier.fillMaxWidth().testTag("browser_url_input")
                    )
                }
            }

            IconButton(onClick = { viewModel.toggleBookmarkCurrentPage() }) {
                Icon(
                    if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Bookmark page",
                    tint = if (isBookmarked) JarvisAmber else JarvisIce,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = { showVaultDrawer = !showVaultDrawer }) {
                Icon(Icons.Default.History, contentDescription = "Bookmarks and history", tint = if (showVaultDrawer) JarvisCyan else JarvisIce, modifier = Modifier.size(16.dp))
            }
        }

        if (activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = JarvisCyan
            )
        }

        if (showVaultDrawer) {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item { Text("BOOKMARKS (${bookmarks.size})", style = MaterialTheme.typography.labelSmall, color = JarvisAmber) }
                items(bookmarks, key = { it.id }) { bm ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle),
                        modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                            showVaultDrawer = false
                            viewModel.openInInternalBrowser(bm.url)
                        }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = JarvisAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(bm.title, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("HISTORY (${history.size})", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        TextButton(onClick = { viewModel.clearBrowserHistory() }) { Text("CLEAR", color = UltronCrimson) }
                    }
                }
                items(history, key = { it.id }) { h ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle),
                        modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                            showVaultDrawer = false
                            viewModel.openInInternalBrowser(h.url)
                        }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(h.title, style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(h.url, style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    val wv = getOrCreateWebView(activeTab.id, activeTab.url)
                    if (container.childCount != 1 || container.getChildAt(0) !== wv) {
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        container.removeAllViews()
                        container.addView(wv)
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
            )
        }
    }
}
