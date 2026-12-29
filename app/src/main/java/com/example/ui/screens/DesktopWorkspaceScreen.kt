package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.JarvisTools
import com.example.engine.UltronFloatingWindowType
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import kotlin.math.roundToInt

private enum class DesktopAppKind(val title: String, val workspaceIdx: Int) {
    AI_MINI("AI Console", 0),
    NOTES_CLIPBOARD("Notes & Clipboard", 0),
    TELEMETRY("System Telemetry", 1),
    CALCULATOR("Sci Calculator", 1),
    SCRATCHPAD("Code & File Transfer", 2),
    GAMING_HUD("Gaming Hub", 3)
}

private data class FloatingWindowState(
    val kind: DesktopAppKind,
    val xPx: Float,
    val yPx: Float,
    val widthDp: Int = 280,
    val heightDp: Int = 185,
    val zOrder: Float = 1f,
    val isOpen: Boolean = true
)

@Composable
fun DesktopWorkspaceScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()

    var activeWorkspace by remember { mutableIntStateOf(0) }
    var topZ by remember { mutableStateOf(5f) }
    var sharedBuffer by remember { mutableStateOf(viewModel.deviceController.readClipboardText()) }
    var initialAligned by remember { mutableStateOf(false) }

    val windows = remember {
        mutableStateListOf(
            FloatingWindowState(DesktopAppKind.AI_MINI, 12f, 8f, 300, 185, 2f, true),
            FloatingWindowState(DesktopAppKind.NOTES_CLIPBOARD, 330f, 8f, 290, 185, 1f, true),
            FloatingWindowState(DesktopAppKind.TELEMETRY, 12f, 8f, 290, 185, 2f, true),
            FloatingWindowState(DesktopAppKind.CALCULATOR, 320f, 8f, 290, 185, 1f, true),
            FloatingWindowState(DesktopAppKind.SCRATCHPAD, 16f, 8f, 340, 200, 2f, true),
            FloatingWindowState(DesktopAppKind.GAMING_HUD, 16f, 8f, 360, 200, 2f, true)
        )
    }

    var miniPrompt by remember { mutableStateOf("") }
    var calcExpr by remember { mutableStateOf("24 * 60 + 3600") }
    var calcOut by remember { mutableStateOf("5040.0") }
    var scratchText by remember { mutableStateOf("// Shared workspace buffer\n") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp)
    ) {
        HudSubScreenHeader(
            title = "Desktop Workspace",
            subtitle = "Multi-workspace floating windows, snap & clipboard transfer",
            onBack = onBack
        )

        // Virtual workspace switcher + Taskbar strip combined cleanly on wide screens or stacked cleanly
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("WS 1: NEURAL", "WS 2: UTILITY", "WS 3: STUDIO", "WS 4: GAMING").forEachIndexed { idx, label ->
                val active = activeWorkspace == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { activeWorkspace = idx }
                        .testTag("desktop_ws_$idx"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary, maxLines = 1)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Taskbar strip showing windows in current workspace (re-open closed ones or focus)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            windows.filter { it.kind.workspaceIdx == activeWorkspace }.forEach { win ->
                val wIdx = windows.indexOf(win)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            topZ += 1f
                            windows[wIdx] = win.copy(isOpen = true, zOrder = topZ)
                        },
                    shape = RoundedCornerShape(8.dp),
                    color = if (win.isOpen) JarvisEmerald.copy(alpha = 0.16f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (win.isOpen) JarvisEmerald.copy(alpha = 0.5f) else JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            if (win.isOpen) "● ${win.kind.title}" else "+ ${win.kind.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (win.isOpen) JarvisEmerald else JarvisTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Direct launch bar for all 10 ULTRON floating multimedia, browser, search & desktop utility windows
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                UltronFloatingWindowType.AI_MUSIC_STUDIO to "+ AI Music",
                UltronFloatingWindowType.MEDIA_PLAYER to "+ Player",
                UltronFloatingWindowType.VIDEO_PLAYER to "+ Video",
                UltronFloatingWindowType.UNIVERSAL_SEARCH to "+ Search",
                UltronFloatingWindowType.WEB_BROWSER to "+ Browser",
                UltronFloatingWindowType.CALCULATOR to "+ Calc",
                UltronFloatingWindowType.TEXT_EDITOR to "+ Editor",
                UltronFloatingWindowType.CLIPBOARD_MANAGER to "+ Clipboard",
                UltronFloatingWindowType.SYSTEM_INFO to "+ SysInfo",
                UltronFloatingWindowType.IMAGE_VIEWER to "+ Photos"
            ).forEach { (winType, label) ->
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { viewModel.openFloatingWindow(winType) }
                        .testTag("desktop_launch_${winType.name}"),
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Desktop canvas with draggable & snappable windows
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(JarvisObsidian.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            val density = LocalDensity.current
            val areaWidthPx = with(density) { maxWidth.toPx() }
            val areaHeightPx = with(density) { maxHeight.toPx() }
            val areaWidthDp = maxWidth.value.toInt().coerceAtLeast(240)
            val areaHeightDp = maxHeight.value.toInt().coerceAtLeast(140)

            LaunchedEffect(areaWidthDp, areaHeightDp) {
                if (!initialAligned && areaWidthDp >= 540) {
                    initialAligned = true
                    val halfW = ((areaWidthDp - 18) / 2).coerceIn(250, 380)
                    val targetH = (areaHeightDp - 8).coerceIn(140, 260)
                    val secondX = with(density) { (halfW + 10).dp.toPx() }
                    windows.forEachIndexed { idx, w ->
                        val isSecond = w.kind == DesktopAppKind.NOTES_CLIPBOARD || w.kind == DesktopAppKind.CALCULATOR
                        val wWidth = if (w.kind == DesktopAppKind.SCRATCHPAD) (areaWidthDp - 16).coerceAtLeast(300) else halfW
                        windows[idx] = w.copy(
                            widthDp = wWidth,
                            heightDp = targetH,
                            xPx = if (isSecond) secondX else 6f,
                            yPx = 4f
                        )
                    }
                }
            }

            windows.forEachIndexed { idx, win ->
                if (win.kind.workspaceIdx == activeWorkspace && win.isOpen) {
                    val effectiveW = win.widthDp.coerceAtMost((areaWidthDp - 4).coerceAtLeast(220))
                    val effectiveH = win.heightDp.coerceAtMost((areaHeightDp - 4).coerceAtLeast(135))
                    val winWidthPx = with(density) { effectiveW.dp.toPx() }
                    val winHeightPx = with(density) { effectiveH.dp.toPx() }
                    val clampedX = win.xPx.coerceIn(0f, (areaWidthPx - winWidthPx).coerceAtLeast(0f))
                    val clampedY = win.yPx.coerceIn(0f, (areaHeightPx - winHeightPx).coerceAtLeast(0f))

                    Surface(
                        modifier = Modifier
                            .zIndex(win.zOrder)
                            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                            .width(effectiveW.dp)
                            .height(effectiveH.dp)
                            .pointerInput(win.kind, areaWidthPx, areaHeightPx) {
                                detectDragGestures(
                                    onDragStart = {
                                        topZ += 1f
                                        windows[idx] = windows[idx].copy(zOrder = topZ)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val cur = windows[idx]
                                        val nx = (cur.xPx + dragAmount.x).coerceIn(0f, (areaWidthPx - winWidthPx).coerceAtLeast(0f))
                                        val ny = (cur.yPx + dragAmount.y).coerceIn(0f, (areaHeightPx - winHeightPx).coerceAtLeast(0f))
                                        windows[idx] = cur.copy(xPx = nx, yPx = ny)
                                    }
                                )
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = JarvisGlassStrong,
                        border = BorderStroke(1.2.dp, JarvisBorderBright),
                        shadowElevation = 8.dp
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Window Titlebar (drag handle + snap + close)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(JarvisCyan.copy(alpha = 0.16f))
                                    .padding(start = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    win.kind.title.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisArcWhite,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        val cur = windows[idx]
                                        val snappedW = (areaWidthDp - 8).coerceAtLeast(240)
                                        val snappedH = (areaHeightDp - 6).coerceAtLeast(145)
                                        windows[idx] = if (cur.widthDp >= snappedW) {
                                            cur.copy(widthDp = (areaWidthDp / 2 - 8).coerceAtLeast(240), heightDp = snappedH, xPx = 6f, yPx = 4f)
                                        } else {
                                            cur.copy(widthDp = snappedW, heightDp = snappedH, xPx = 4f, yPx = 2f)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ViewSidebar, contentDescription = "Snap window", tint = JarvisIce, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val cur = windows[idx]
                                        windows[idx] = cur.copy(isOpen = false)
                                    }
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close window", tint = JarvisIce, modifier = Modifier.size(16.dp))
                                }
                            }

                            // Window Body
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (win.kind) {
                                    DesktopAppKind.AI_MINI -> {
                                        val lastModelReply = streamingReply.ifBlank {
                                            messages.lastOrNull { it.role == "model" }?.content ?: "Standing by inside workspace."
                                        }
                                        Text(lastModelReply, style = MaterialTheme.typography.bodySmall, color = JarvisTextPrimary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedTextField(
                                                value = miniPrompt,
                                                onValueChange = { miniPrompt = it },
                                                placeholder = { Text("Command...", color = JarvisTextMuted) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = JarvisCyan,
                                                    unfocusedBorderColor = JarvisBorderSubtle,
                                                    focusedTextColor = JarvisArcWhite,
                                                    unfocusedTextColor = JarvisTextPrimary
                                                )
                                            )
                                            Surface(
                                                modifier = Modifier.height(48.dp).clickable {
                                                    if (miniPrompt.isNotBlank()) {
                                                        viewModel.sendUserMessage(miniPrompt)
                                                        miniPrompt = ""
                                                    }
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisCyan
                                            ) {
                                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                                    Text("GO", style = MaterialTheme.typography.labelSmall, color = JarvisObsidian)
                                                }
                                            }
                                        }
                                    }
                                    DesktopAppKind.NOTES_CLIPBOARD -> {
                                        Text("CLIPBOARD BRIDGE", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                        Text(sharedBuffer.ifBlank { "(Clipboard empty)" }, style = MaterialTheme.typography.bodySmall, color = JarvisIce, maxLines = 2)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    sharedBuffer = viewModel.deviceController.readClipboardText()
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisGlass,
                                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                                    Icon(Icons.Default.ContentPaste, null, tint = JarvisIce, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("PULL", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                                }
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    if (sharedBuffer.isNotBlank()) {
                                                        viewModel.addNote("NOTE", sharedBuffer.take(90))
                                                    }
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisEmerald.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, JarvisEmerald)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("SAVE NOTE", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                                }
                                            }
                                        }
                                        Text("Pending Tasks: ${notes.count { !it.isCompleted }}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                                    }
                                    DesktopAppKind.TELEMETRY -> {
                                        Text("BATTERY: ${telemetry.batteryPercent}% (${telemetry.chargingSource})", style = MaterialTheme.typography.bodySmall, color = JarvisEmerald)
                                        Text("RAM FREE: %.2f / %.2f GB".format(telemetry.ramAvailableGb, telemetry.ramTotalGb), style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                        Text("STORAGE FREE: %.1f / %.1f GB".format(telemetry.storageAvailableGb, telemetry.storageTotalGb), style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                        Text("NETWORK: ${telemetry.networkType}", style = MaterialTheme.typography.bodySmall, color = JarvisIce)
                                    }
                                    DesktopAppKind.CALCULATOR -> {
                                        OutlinedTextField(
                                            value = calcExpr,
                                            onValueChange = {
                                                calcExpr = it
                                                calcOut = JarvisTools.evaluateExpression(it).fold(
                                                    onSuccess = { v -> v.toString() },
                                                    onFailure = { "Invalid" }
                                                )
                                            },
                                            singleLine = true,
                                            label = { Text("Expression") }
                                        )
                                        Text("RESULT = $calcOut", style = MaterialTheme.typography.titleMedium, color = JarvisEmerald)
                                        Surface(
                                            modifier = Modifier.height(48.dp).clickable {
                                                sharedBuffer = calcOut
                                                viewModel.deviceController.copyToClipboard("Calc Result", calcOut)
                                                viewModel.showBanner("Copied $calcOut to clipboard")
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = JarvisGlass,
                                            border = BorderStroke(1.dp, JarvisBorderSubtle)
                                        ) {
                                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.ContentCopy, null, tint = JarvisCyan, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("SYNC TO CLIPBOARD", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                            }
                                        }
                                    }
                                    DesktopAppKind.SCRATCHPAD -> {
                                        OutlinedTextField(
                                            value = scratchText,
                                            onValueChange = { scratchText = it },
                                            label = { Text("Cross-Window Transfer Pad") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    sharedBuffer = scratchText
                                                    viewModel.deviceController.copyToClipboard("Ultron Pad", scratchText)
                                                    viewModel.showBanner("Copied to system clipboard.")
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisCyan.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, JarvisBorderBright)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("COPY", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                                }
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    viewModel.saveDevFile("desktop_snippet.txt", scratchText)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisEmerald.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, JarvisEmerald)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("SEND TO STUDIO", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                                }
                                            }
                                        }
                                    }
                                    DesktopAppKind.GAMING_HUD -> {
                                        Text(
                                            "GAMING WORKSPACE (No overclock claims • Real Android metrics)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = JarvisCyan
                                        )
                                        Text(
                                            "BATTERY: ${telemetry.batteryPercent}% • ${telemetry.batteryTempC.toInt()}°C • RAM FREE: %.1f GB".format(telemetry.ramAvailableGb),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = JarvisEmerald
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    viewModel.mediaManager.toggleAudioPlayPause()
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisCyan.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, JarvisBorderBright)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("PLAY / PAUSE", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                                }
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    viewModel.mediaManager.closeAndReleaseAudio()
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = UltronCrimson.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, UltronCrimson)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("STOP AUDIO", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    viewModel.appLauncher.openSystemSettings(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisGlass,
                                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("DND SETTINGS", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                                }
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f).height(48.dp).clickable {
                                                    viewModel.openFloatingWindow(UltronFloatingWindowType.SYSTEM_INFO)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisGlass,
                                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("SYS OVERLAY", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
