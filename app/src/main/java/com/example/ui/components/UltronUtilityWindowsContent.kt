package com.example.ui.components

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.engine.FreeformWindowHelper
import com.example.engine.JarvisTools
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

@Composable
fun CalculatorWindowBody() {
    var expr by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("0") }

    val buttons = listOf(
        listOf("7", "8", "9", "/"),
        listOf("4", "5", "6", "*"),
        listOf("1", "2", "3", "-"),
        listOf("0", ".", "C", "+"),
        listOf("(", ")", "DEL", "=")
    )

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = JarvisObsidian,
            border = BorderStroke(1.dp, JarvisBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.End) {
                Text(
                    text = expr.ifBlank { "0" },
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = result,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = JarvisCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        buttons.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                row.forEach { key ->
                    val isEq = key == "="
                    val isClr = key == "C" || key == "DEL"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isEq -> JarvisCyan.copy(alpha = 0.28f)
                            isClr -> UltronCrimson.copy(alpha = 0.18f)
                            else -> JarvisGlass
                        },
                        border = BorderStroke(1.dp, if (isEq) JarvisBorderBright else JarvisBorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable {
                                when (key) {
                                    "C" -> { expr = ""; result = "0" }
                                    "DEL" -> expr = expr.dropLast(1)
                                    "=" -> {
                                        val evaluated = JarvisTools.evaluateExpression(expr)
                                        result = evaluated.getOrNull()?.let {
                                            if (it % 1.0 == 0.0) it.toLong().toString() else "%.4f".format(it).trimEnd('0').trimEnd('.')
                                        } ?: "Error"
                                    }
                                    else -> expr += key
                                }
                            }
                            .testTag("calc_btn_$key")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isEq) JarvisArcWhite else if (isClr) UltronCrimson else JarvisIce
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextEditorWindowBody(viewModel: JarvisViewModel) {
    var filename by remember { mutableStateOf("ultron_note.txt") }
    var text by remember { mutableStateOf("") }
    val wordCount = remember(text) { text.trim().split(Regex("\\s+")).count { it.isNotBlank() } }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = filename,
                onValueChange = { filename = it },
                singleLine = true,
                placeholder = { Text("Filename", color = JarvisTextMuted) },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                viewModel.deviceController.copyToClipboard(text, filename)
                viewModel.showBanner("Copied text to clipboard.")
            }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy text", tint = JarvisCyan)
            }
            IconButton(onClick = {
                if (text.isNotBlank()) {
                    viewModel.addNote("NOTE", "$filename: ${text.take(280)}")
                    viewModel.showBanner("Saved draft to ULTRON Notes.")
                }
            }) {
                Icon(Icons.Default.Save, contentDescription = "Save note", tint = JarvisEmerald)
            }
            IconButton(onClick = {
                if (text.isNotBlank()) viewModel.sendUserMessage(text)
            }) {
                Icon(Icons.Default.Send, contentDescription = "Send to AI", tint = JarvisIce)
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Write notes, emails, code, or paste AI output here...", color = JarvisTextMuted) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("editor_window_input")
        )
        Text(
            text = "$wordCount words • ${text.length} chars",
            style = MaterialTheme.typography.labelSmall,
            color = JarvisTextMuted
        )
    }
}

@Composable
fun ClipboardManagerWindowBody(viewModel: JarvisViewModel) {
    val entries = remember { mutableStateListOf<Pair<String, Boolean>>() } // text to pinned
    var current by remember { mutableStateOf(viewModel.deviceController.readClipboardText()) }
    var searchQuery by remember { mutableStateOf("") }
    var revealSensitive by remember { mutableStateOf(false) }

    val filtered = entries
        .filter { searchQuery.isBlank() || it.first.contains(searchQuery, ignoreCase = true) }
        .sortedByDescending { it.second }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SelectableStudioChip(label = "Read", selected = true, modifier = Modifier.weight(1f)) {
                val clip = viewModel.deviceController.readClipboardText()
                current = clip
                if (clip.isNotBlank() && entries.none { it.first == clip }) {
                    entries.add(0, clip to false)
                }
            }
            SelectableStudioChip(label = if (revealSensitive) "Mask" else "Reveal", selected = revealSensitive, modifier = Modifier.weight(1f)) {
                revealSensitive = !revealSensitive
            }
            SelectableStudioChip(label = "Ask AI", selected = false, modifier = Modifier.weight(1f)) {
                if (current.isNotBlank()) {
                    val guarded = com.example.engine.UltronPromptSecurityGuard
                        .wrapUntrustedExternalContent("clipboard", current)
                    viewModel.sendUserMessage("Explain or summarize this safely:\n${guarded.safeText}")
                }
            }
            SelectableStudioChip(label = "Clear", selected = false, modifier = Modifier.weight(1f)) {
                entries.clear()
                current = ""
            }
        }
        androidx.compose.material3.OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search clipboard history...", color = JarvisTextMuted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("clipboard_search_input")
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = JarvisObsidian,
            border = BorderStroke(1.dp, JarvisBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            val isCurrentSensitive = com.example.engine.JarvisTools.containsSensitiveOtp(current)
            val displayCurrent = when {
                current.isBlank() -> "Clipboard is currently empty."
                isCurrentSensitive && !revealSensitive -> com.example.engine.UltronSecurityManager.sanitizeForLogOrBackup(current)
                else -> current
            }
            Text(
                text = if (isCurrentSensitive && !revealSensitive) "SENSITIVE MASKED • $displayCurrent" else displayCurrent,
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrentSensitive && !revealSensitive) JarvisAmber else JarvisArcWhite,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(8.dp)
            )
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(filtered, key = { it.first }) { (item, pinned) ->
                val sensitive = com.example.engine.JarvisTools.containsSensitiveOtp(item)
                val shown = if (sensitive && !revealSensitive) com.example.engine.UltronSecurityManager.sanitizeForLogOrBackup(item) else item
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (pinned) JarvisCyan.copy(alpha = 0.14f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (pinned) JarvisBorderBright else JarvisBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = (if (pinned) "★ " else "") + shown,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sensitive && !revealSensitive) JarvisAmber else JarvisIce,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val idx = entries.indexOfFirst { it.first == item }
                            if (idx >= 0) entries[idx] = item to !pinned
                        }) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = if (pinned) "Unpin item" else "Pin item",
                                tint = if (pinned) JarvisAmber else JarvisTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { viewModel.deviceController.copyToClipboard(item, "ULTRON") }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Copy entry", tint = JarvisCyan, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { entries.removeAll { it.first == item } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = UltronCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SystemInfoWindowBody(viewModel: JarvisViewModel) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
    val freeformOk = remember(context) { FreeformWindowHelper.isFreeformSupported(context) }
    val ramUsedPct = if (telemetry.ramTotalGb > 0) {
        (((telemetry.ramTotalGb - telemetry.ramAvailableGb) / telemetry.ramTotalGb) * 100.0).toInt().coerceIn(0, 100)
    } else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SysInfoRow("Device", telemetry.deviceModel)
        SysInfoRow("OS Version", telemetry.androidVersion)
        SysInfoRow("ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown")
        SysInfoRow("CPU Cores", "$cpuCores cores")
        SysInfoRow("RAM Usage", "$ramUsedPct% (${"%.1f".format(telemetry.ramTotalGb - telemetry.ramAvailableGb)} / ${"%.1f".format(telemetry.ramTotalGb)} GB)")
        SysInfoRow("Storage Free", "${"%.1f".format(telemetry.storageAvailableGb)} / ${"%.1f".format(telemetry.storageTotalGb)} GB")
        SysInfoRow("Battery", "${telemetry.batteryPercent}% • ${telemetry.batteryTempC}°C • ${telemetry.batteryVoltageMv} mV")
        SysInfoRow("Network", "${telemetry.networkType} • Online: ${telemetry.isOnline}")
        SysInfoRow("Bluetooth", if (telemetry.bluetoothEnabled) "Enabled" else "Off")
        SysInfoRow("Freeform Apps", if (freeformOk) "Supported/Enabled" else "Disabled in ROM/Dev Options")
        SysInfoRow("Accessibility", if (telemetry.isAccessibilityEnabled) "Active" else "Off")
        SysInfoRow("Notif Listener", if (telemetry.hasNotificationListener) "Active" else "Off")
        Spacer(Modifier.height(4.dp))
        SelectableStudioChip(label = "Refresh Telemetry", selected = true, modifier = Modifier.fillMaxWidth()) {
            viewModel.refreshTelemetry()
        }
    }
}

@Composable
private fun SysInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JarvisGlass, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
        Text(value, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ImageViewerWindowBody() {
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            scale = 1f; offsetX = 0f; offsetY = 0f
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectableStudioChip(label = "Pick Photo", selected = true, modifier = Modifier.weight(1f)) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            SelectableStudioChip(label = "Reset Zoom", selected = false, modifier = Modifier.weight(1f)) {
                scale = 1f; offsetX = 0f; offsetY = 0f
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(JarvisVoid, RoundedCornerShape(10.dp))
                .pointerInput(pickedUri) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offsetX += pan.x
                        offsetY += pan.y
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (pickedUri == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(36.dp))
                    Text("Pick any photo via Android Photo Picker", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                }
            } else {
                AsyncImage(
                    model = pickedUri,
                    contentDescription = "Selected image preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offsetX, translationY = offsetY)
                )
            }
        }
    }
}
