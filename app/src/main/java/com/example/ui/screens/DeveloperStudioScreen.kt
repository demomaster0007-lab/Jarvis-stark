package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.DeveloperWorkspaceEngine
import com.example.engine.SyntaxTokenKind
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.StatusPill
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

@Composable
fun DeveloperStudioScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val devFiles by viewModel.devFiles.collectAsStateWithLifecycle()
    val aiOutput by viewModel.devAiOutput.collectAsStateWithLifecycle()
    val busy by viewModel.devBusy.collectAsStateWithLifecycle()
    val apiProbeBusy by viewModel.apiProbeBusy.collectAsStateWithLifecycle()
    val apiProbeResult by viewModel.apiProbeResult.collectAsStateWithLifecycle()

    var activeModeTab by remember { mutableIntStateOf(0) } // 0=Editor & AI, 1=API Tester
    var selectedFileName by remember { mutableStateOf("") }
    var editorText by remember { mutableStateOf("") }
    var extraPrompt by remember { mutableStateOf("") }
    var codeSearchQuery by remember { mutableStateOf("") }
    var syntaxPreviewMode by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showSnapshotsDialog by remember { mutableStateOf(false) }

    // API tester state
    var apiMethod by remember { mutableStateOf("GET") }
    var apiUrl by remember { mutableStateOf("https://httpbin.org/get") }
    var apiJsonBody by remember { mutableStateOf("{\"ping\":\"ultron\"}") }

    LaunchedEffect(devFiles) {
        if (selectedFileName.isBlank() && devFiles.isNotEmpty()) {
            selectedFileName = devFiles.first().name
            editorText = devFiles.first().content
        }
    }

    val searchMatches = remember(codeSearchQuery, devFiles) {
        if (codeSearchQuery.trim().length >= 2) viewModel.devEngine.searchAcrossFiles(codeSearchQuery)
        else emptyList()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp
        val compactHeight = maxHeight < 520.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 6.dp else 8.dp)
        ) {
            HudSubScreenHeader(
                title = "Developer Studio",
                subtitle = "Code search, syntax view, JSON formatter, API tester & snapshots",
                onBack = onBack,
                trailing = {
                    Row {
                        IconButton(onClick = { showSnapshotsDialog = true }) {
                            Icon(Icons.Default.History, contentDescription = "Version snapshots", tint = JarvisIce)
                        }
                        IconButton(onClick = { showNewFileDialog = true }, modifier = Modifier.testTag("dev_new_file_btn")) {
                            Icon(Icons.Default.Add, contentDescription = "Create file", tint = JarvisCyan)
                        }
                    }
                }
            )

            // Studio mode switch: Code Editor vs HTTP API Tester
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "CODE WORKSPACE", 1 to "API ENDPOINT TESTER").forEach { (idx, lbl) ->
                    val active = activeModeTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { activeModeTab = idx }
                            .testTag("dev_tab_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextMuted)
                        }
                    }
                }
            }

            if (activeModeTab == 1) {
                // HTTP API Endpoint Tester
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Api, null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                            Text("LIVE HTTP / REST PROBE", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                            if (apiProbeBusy) {
                                Spacer(Modifier.width(8.dp))
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = JarvisCyan, strokeWidth = 2.dp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("GET", "POST", "PUT").forEach { m ->
                                val selected = apiMethod == m
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { apiMethod = m }
                                        .testTag("dev_api_method_$m"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (selected) JarvisCyan else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(m, style = MaterialTheme.typography.labelSmall, color = if (selected) JarvisArcWhite else JarvisTextMuted)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = apiUrl,
                            onValueChange = { apiUrl = it },
                            label = { Text("Endpoint URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("dev_api_url_input")
                        )
                        if (apiMethod == "POST" || apiMethod == "PUT") {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = apiJsonBody,
                                onValueChange = { apiJsonBody = it },
                                label = { Text("JSON Body") },
                                modifier = Modifier.fillMaxWidth().height(90.dp).testTag("dev_api_body_input"),
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { viewModel.runDevApiProbe(apiMethod, apiUrl, apiJsonBody) }
                                .testTag("dev_api_send_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisEmerald.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, JarvisEmerald)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("SEND REQUEST", style = MaterialTheme.typography.labelMedium, color = JarvisEmerald)
                            }
                        }
                    }

                    apiProbeResult?.let { res ->
                        HudGlassCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            borderColor = if (res.statusCode in 200..299) JarvisEmerald.copy(alpha = 0.6f) else JarvisCoral.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    label = if (res.statusCode > 0) "HTTP ${res.statusCode}" else "ERROR",
                                    color = if (res.statusCode in 200..299) JarvisEmerald else JarvisCoral
                                )
                                Text("${res.durationMs} ms", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                            }
                            if (res.headersSummary.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(res.headersSummary, style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = res.body.ifBlank { "(empty response body)" },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = JarvisArcWhite
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            } else {
                // Cross-file search bar
                OutlinedTextField(
                    value = codeSearchQuery,
                    onValueChange = { codeSearchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                    placeholder = { Text("Search across workspace files...", color = JarvisTextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("dev_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = JarvisBorderSubtle,
                        focusedContainerColor = JarvisGlass,
                        unfocusedContainerColor = JarvisGlass
                    )
                )

                if (searchMatches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        searchMatches.take(8).forEach { m ->
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable {
                                        val found = devFiles.firstOrNull { it.name == m.fileName }
                                        if (found != null) {
                                            selectedFileName = found.name
                                            editorText = found.content
                                            codeSearchQuery = ""
                                        }
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisAmber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisAmber.copy(alpha = 0.6f))
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("${m.fileName}:${m.lineNumber}", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                                }
                            }
                        }
                    }
                }

                // File selector strip (>= 48.dp touch target)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    devFiles.forEach { file ->
                        val active = file.name == selectedFileName
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    selectedFileName = file.name
                                    editorText = file.content
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                            border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Code, null, tint = if (active) JarvisCyan else JarvisIce, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(file.name, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                            }
                        }
                    }
                }

                @Composable
                fun EditorCard(modifier: Modifier = Modifier) {
                    val isJson = selectedFileName.endsWith(".json", ignoreCase = true)
                    HudGlassCard(modifier = modifier.padding(horizontal = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "SOURCE / ERROR BUFFER • $selectedFileName",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisCyan,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                modifier = Modifier.height(48.dp).clickable {
                                    if (selectedFileName.isNotBlank()) viewModel.saveDevFile(selectedFileName, editorText)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisEmerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisEmerald)
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Save, null, tint = JarvisEmerald, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("SAVE", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        // Syntax highlight toggle & Format JSON buttons
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { syntaxPreviewMode = !syntaxPreviewMode }
                                    .testTag("dev_syntax_toggle_btn"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (syntaxPreviewMode) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                border = BorderStroke(1.dp, if (syntaxPreviewMode) JarvisCyan else JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(if (syntaxPreviewMode) "EDIT SOURCE" else "SYNTAX VIEW", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        DeveloperWorkspaceEngine.formatJson(editorText)
                                            .onSuccess { editorText = it; viewModel.showBanner("JSON formatted.") }
                                            .onFailure { viewModel.showBanner(it.localizedMessage ?: "Not valid JSON.") }
                                    }
                                    .testTag("dev_format_json_btn"),
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("FORMAT JSON", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (syntaxPreviewMode) {
                            val highlighted = remember(editorText, isJson) {
                                buildAnnotatedString {
                                    editorText.lines().forEachIndexed { idx, line ->
                                        withStyle(SpanStyle(color = JarvisTextMuted)) {
                                            append("${(idx + 1).toString().padStart(3)} ")
                                        }
                                        DeveloperWorkspaceEngine.tokenizeSyntaxLine(line, isJson = isJson).forEach { tok ->
                                            val style = when (tok.kind) {
                                                SyntaxTokenKind.KEYWORD -> SpanStyle(color = JarvisCyan, fontWeight = FontWeight.Bold)
                                                SyntaxTokenKind.STRING -> SpanStyle(color = JarvisEmerald)
                                                SyntaxTokenKind.COMMENT -> SpanStyle(color = JarvisTextMuted)
                                                SyntaxTokenKind.NUMBER -> SpanStyle(color = JarvisAmber)
                                                SyntaxTokenKind.NORMAL -> SpanStyle(color = JarvisArcWhite)
                                            }
                                            withStyle(style) { append(tok.text) }
                                        }
                                        append("\n")
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (compactHeight) 128.dp else 200.dp)
                                    .testTag("dev_syntax_preview"),
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Text(
                                    text = highlighted,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(10.dp)
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = editorText,
                                onValueChange = { editorText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (compactHeight) 128.dp else 200.dp)
                                    .testTag("dev_code_editor"),
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = JarvisCyan,
                                    unfocusedBorderColor = JarvisBorderSubtle,
                                    focusedTextColor = JarvisArcWhite,
                                    unfocusedTextColor = JarvisTextPrimary
                                )
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = extraPrompt,
                            onValueChange = { extraPrompt = it },
                            placeholder = { Text("Paste stacktrace, Gradle error, or code requirement...", color = JarvisTextMuted) },
                            singleLine = compactHeight,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "EXPLAIN" to "EXPLAIN",
                                "DEBUG" to "DEBUG ERROR",
                                "GENERATE" to "GENERATE",
                                "STRUCTURE" to "PROJECT"
                            ).forEach { (mode, lbl) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.runDevAiAssist(mode, selectedFileName, editorText, extraPrompt) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = JarvisCyan.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, JarvisBorderBright)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                    }
                                }
                            }
                        }
                    }
                }

                @Composable
                fun AnalysisCard(modifier: Modifier = Modifier) {
                    HudGlassCard(
                        modifier = modifier.padding(horizontal = 4.dp),
                        borderColor = JarvisAmber.copy(alpha = 0.6f)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.BugReport, null, tint = JarvisAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CODING AGENT ANALYSIS", style = MaterialTheme.typography.labelLarge, color = JarvisAmber)
                            }
                            if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = JarvisCyan, strokeWidth = 2.dp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            aiOutput.ifBlank {
                                if (busy) "Analyzing code & architecture via Gemini..."
                                else "Select EXPLAIN, DEBUG ERROR, GENERATE, or PROJECT to inspect the active file."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextPrimary
                        )
                    }
                }

                if (wideLandscape) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            EditorCard(modifier = Modifier.fillMaxWidth())
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            AnalysisCard(modifier = Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorCard(modifier = Modifier.fillMaxWidth())
                        if (busy || aiOutput.isNotBlank()) {
                            AnalysisCard(modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        var nameInput by remember { mutableStateOf("NewHelper.kt") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create Workspace File") },
            text = { OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Filename") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val clean = nameInput.trim()
                    if (clean.isNotBlank()) {
                        selectedFileName = clean
                        editorText = "// Created in ULTRON Developer Studio\n"
                        viewModel.saveDevFile(clean, editorText)
                    }
                    showNewFileDialog = false
                }) { Text("CREATE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text("CANCEL") } }
        )
    }

    if (showSnapshotsDialog) {
        val snaps = remember(selectedFileName, devFiles) {
            viewModel.devEngine.listSnapshotsFor(selectedFileName)
        }
        AlertDialog(
            onDismissRequest = { showSnapshotsDialog = false },
            title = { Text("Snapshots: $selectedFileName") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (snaps.isEmpty()) {
                        Text("No snapshots yet. Tap SAVE before making edits to archive a rollback copy.")
                    } else {
                        snaps.forEach { snap ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        viewModel.restoreDevSnapshot(selectedFileName, snap.snapshotName)
                                        showSnapshotsDialog = false
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text("Restore ${snap.snapshotName}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSnapshotsDialog = false }) { Text("CLOSE") } }
        )
    }
}
