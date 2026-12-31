package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppUsageEntity
import com.example.data.local.FileHistoryEntity
import com.example.engine.AppSystemCategory
import com.example.engine.ExternalDisplayInfo
import com.example.engine.InstalledAppInfo
import com.example.engine.UltronFloatingWindowType
import com.example.ui.theme.DesktopIconPackStyle
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson

enum class StartMenuLayoutMode(val label: String) {
    WINDOWS_11("Windows 11 Fluent"),
    COMPACT_LIST("Compact PC List"),
    ULTRON_HUD("ULTRON Tactical HUD");

    companion object {
        fun fromId(raw: String): StartMenuLayoutMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WINDOWS_11
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UltronStartMenu(
    layoutMode: StartMenuLayoutMode,
    iconPack: DesktopIconPackStyle,
    userTitle: String,
    installedApps: List<InstalledAppInfo>,
    pinnedAppPackages: Set<String>,
    frequentApps: List<AppUsageEntity>,
    recentFiles: List<FileHistoryEntity>,
    externalDisplays: List<ExternalDisplayInfo>,
    onDismiss: () -> Unit,
    onOpenWindow: (UltronFloatingWindowType) -> Unit,
    onLaunchAppFloating: (InstalledAppInfo) -> Unit,
    onLaunchAppFull: (InstalledAppInfo) -> Unit,
    onLaunchAppOnDisplay: (InstalledAppInfo, Int) -> Unit,
    onTogglePinStart: (InstalledAppInfo) -> Unit,
    onAddAppShortcutToDesktop: (InstalledAppInfo) -> Unit,
    onOpenAppInfo: (InstalledAppInfo) -> Unit,
    onOpenFileExplorer: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockDesktop: () -> Unit,
    onExitToCockpit: () -> Unit,
    onStopAllServices: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val tokens = LocalUltronThemeTokens.current
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Pinned/Recommended, 1 = All Apps, 2 = ULTRON Tools
    var categoryFilter by remember { mutableStateOf<AppSystemCategory?>(null) }
    var showPowerMenu by remember { mutableStateOf(false) }

    val q = searchQuery.trim().lowercase()
    val filteredApps = remember(installedApps, q, categoryFilter) {
        installedApps.filter { app ->
            val catOk = categoryFilter == null || app.category == categoryFilter
            val qOk = q.isBlank() || app.label.lowercase().contains(q) || app.packageName.lowercase().contains(q)
            catOk && qOk
        }
    }
    val pinnedApps = remember(installedApps, pinnedAppPackages) {
        val byPkg = installedApps.associateBy { it.packageName }
        val explicit = pinnedAppPackages.mapNotNull { byPkg[it] }
        explicit.ifEmpty { installedApps.take(8) }
    }
    val builtInWindows = remember(q) {
        UltronFloatingWindowType.entries.filter {
            q.isBlank() || it.title.lowercase().contains(q)
        }
    }

    val panelWidth = when (layoutMode) {
        StartMenuLayoutMode.COMPACT_LIST -> 380.dp
        else -> 560.dp
    }

    Surface(
        modifier = modifier
            .widthIn(max = panelWidth)
            .fillMaxWidth(0.92f)
            .heightIn(max = 460.dp)
            .testTag("ultron_start_menu"),
        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtLeast(12.dp)),
        color = tokens.surface.copy(alpha = 0.97f),
        border = BorderStroke(tokens.borderThickness.coerceAtMost(1.4.dp), tokens.primary.copy(alpha = 0.55f)),
        shadowElevation = 18.dp
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top Instant Search Row
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = tokens.primary) },
                    placeholder = { Text("Search apps, tools, recent files...", color = tokens.textMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("start_menu_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.primary,
                        unfocusedBorderColor = tokens.border,
                        focusedTextColor = tokens.textPrimary,
                        unfocusedTextColor = tokens.textPrimary
                    )
                )
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("start_menu_close_btn")) {
                    Icon(Icons.Default.Close, contentDescription = "Close Start Menu", tint = tokens.textSecondary)
                }
            }

            // Section Tabs (>= 48.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Pinned & Recent", "All Apps (${installedApps.size})", "ULTRON Tools").forEachIndexed { idx, label ->
                    val sel = activeTab == idx && q.isBlank()
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                activeTab = idx
                                searchQuery = ""
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, if (sel) tokens.primary else tokens.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Main Start Content
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 160.dp, max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (q.isNotBlank()) {
                    Text("ULTRON WINDOWS & TOOLS", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    builtInWindows.take(6).forEach { win ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    onDismiss()
                                    onOpenWindow(win)
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.surfaceElevated,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(iconForDesktopWindow(win), contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                                Text(win.title, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, modifier = Modifier.weight(1f))
                                Text("OPEN", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                            }
                        }
                    }
                    Text("INSTALLED ANDROID APPS (${filteredApps.size})", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    filteredApps.take(12).forEach { app ->
                        StartAppRow(
                            app = app,
                            isPinned = app.packageName in pinnedAppPackages,
                            externalDisplays = externalDisplays,
                            onLaunchFloating = { onDismiss(); onLaunchAppFloating(app) },
                            onLaunchFull = { onDismiss(); onLaunchAppFull(app) },
                            onLaunchOnDisplay = { d -> onDismiss(); onLaunchAppOnDisplay(app, d) },
                            onTogglePin = { onTogglePinStart(app) },
                            onAddToDesktop = { onAddAppShortcutToDesktop(app) },
                            onAppInfo = { onOpenAppInfo(app) }
                        )
                    }
                    val matchingFiles = recentFiles.filter { it.displayName.lowercase().contains(q) }.take(5)
                    if (matchingFiles.isNotEmpty()) {
                        Text("RECENT FILES", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                        matchingFiles.forEach { f ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable {
                                        onDismiss()
                                        onOpenFileExplorer()
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.surfaceElevated
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = tokens.secondary, modifier = Modifier.size(18.dp))
                                    Text(f.displayName, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                } else when (activeTab) {
                    0 -> {
                        Text("PINNED APPS", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                        if (layoutMode == StartMenuLayoutMode.COMPACT_LIST) {
                            pinnedApps.forEach { app ->
                                StartAppRow(
                                    app = app,
                                    isPinned = app.packageName in pinnedAppPackages,
                                    externalDisplays = externalDisplays,
                                    onLaunchFloating = { onDismiss(); onLaunchAppFloating(app) },
                                    onLaunchFull = { onDismiss(); onLaunchAppFull(app) },
                                    onLaunchOnDisplay = { d -> onDismiss(); onLaunchAppOnDisplay(app, d) },
                                    onTogglePin = { onTogglePinStart(app) },
                                    onAddToDesktop = { onAddAppShortcutToDesktop(app) },
                                    onAppInfo = { onOpenAppInfo(app) }
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier.fillMaxWidth().heightIn(max = 175.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(2.dp)
                            ) {
                                items(pinnedApps.take(8), key = { it.packageName }) { app ->
                                    StartAppGridTile(
                                        app = app,
                                        isPinned = app.packageName in pinnedAppPackages,
                                        iconPack = iconPack,
                                        externalDisplays = externalDisplays,
                                        onLaunchFloating = { onDismiss(); onLaunchAppFloating(app) },
                                        onLaunchFull = { onDismiss(); onLaunchAppFull(app) },
                                        onLaunchOnDisplay = { d -> onDismiss(); onLaunchAppOnDisplay(app, d) },
                                        onTogglePin = { onTogglePinStart(app) },
                                        onAddToDesktop = { onAddAppShortcutToDesktop(app) },
                                        onAppInfo = { onOpenAppInfo(app) }
                                    )
                                }
                            }
                        }

                        if (frequentApps.isNotEmpty() || recentFiles.isNotEmpty()) {
                            Text("RECOMMENDED & RECENT", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                            frequentApps.take(3).forEach { used ->
                                val match = installedApps.firstOrNull { it.packageName == used.packageName }
                                if (match != null) {
                                    StartAppRow(
                                        app = match,
                                        isPinned = match.packageName in pinnedAppPackages,
                                        externalDisplays = externalDisplays,
                                        onLaunchFloating = { onDismiss(); onLaunchAppFloating(match) },
                                        onLaunchFull = { onDismiss(); onLaunchAppFull(match) },
                                        onLaunchOnDisplay = { d -> onDismiss(); onLaunchAppOnDisplay(match, d) },
                                        onTogglePin = { onTogglePinStart(match) },
                                        onAddToDesktop = { onAddAppShortcutToDesktop(match) },
                                        onAppInfo = { onOpenAppInfo(match) }
                                    )
                                }
                            }
                            recentFiles.take(3).forEach { file ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clickable {
                                            onDismiss()
                                            onOpenFileExplorer()
                                        },
                                    shape = RoundedCornerShape(8.dp),
                                    color = tokens.surfaceElevated.copy(alpha = 0.72f)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = tokens.secondary, modifier = Modifier.size(16.dp))
                                        Text("${file.displayName} (${file.action})", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.height(48.dp).clickable { categoryFilter = null },
                                shape = RoundedCornerShape(50),
                                color = if (categoryFilter == null) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                                border = BorderStroke(1.dp, if (categoryFilter == null) tokens.primary else tokens.border)
                            ) {
                                Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text("ALL", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                                }
                            }
                            listOf(
                                AppSystemCategory.BROWSER,
                                AppSystemCategory.SOCIAL,
                                AppSystemCategory.PRODUCTIVITY,
                                AppSystemCategory.MUSIC,
                                AppSystemCategory.VIDEO,
                                AppSystemCategory.SETTINGS,
                                AppSystemCategory.GAME
                            ).forEach { cat ->
                                val sel = categoryFilter == cat
                                Surface(
                                    modifier = Modifier.height(48.dp).clickable { categoryFilter = cat },
                                    shape = RoundedCornerShape(50),
                                    color = if (sel) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                                    border = BorderStroke(1.dp, if (sel) tokens.primary else tokens.border)
                                ) {
                                    Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                        Text(cat.label, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                                    }
                                }
                            }
                        }
                        filteredApps.take(40).forEach { app ->
                            StartAppRow(
                                app = app,
                                isPinned = app.packageName in pinnedAppPackages,
                                externalDisplays = externalDisplays,
                                onLaunchFloating = { onDismiss(); onLaunchAppFloating(app) },
                                onLaunchFull = { onDismiss(); onLaunchAppFull(app) },
                                onLaunchOnDisplay = { d -> onDismiss(); onLaunchAppOnDisplay(app, d) },
                                onTogglePin = { onTogglePinStart(app) },
                                onAddToDesktop = { onAddAppShortcutToDesktop(app) },
                                onAppInfo = { onOpenAppInfo(app) }
                            )
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(2.dp)
                        ) {
                            items(builtInWindows, key = { it.name }) { win ->
                                Surface(
                                    modifier = Modifier
                                        .height(64.dp)
                                        .clickable {
                                            onDismiss()
                                            onOpenWindow(win)
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = tokens.surfaceElevated.copy(alpha = 0.84f),
                                    border = BorderStroke(1.dp, tokens.border)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(iconForDesktopWindow(win), contentDescription = win.title, tint = tokens.primary, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.height(3.dp))
                                        Text(win.title, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Profile, Settings & Power Footer
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tokens.surfaceElevated.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, tokens.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = CircleShape, color = tokens.primary.copy(alpha = 0.22f), modifier = Modifier.size(32.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column {
                            Text("ULTRON Operator", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
                            Text("Mode: $userTitle", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = tokens.textMuted)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onDismiss(); onOpenFileExplorer() }) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "File Explorer", tint = tokens.textPrimary)
                        }
                        IconButton(onClick = { onDismiss(); onOpenSettings() }) {
                            Icon(Icons.Default.Settings, contentDescription = "ULTRON Settings", tint = tokens.primary)
                        }
                        Box {
                            IconButton(
                                onClick = { showPowerMenu = true },
                                modifier = Modifier.testTag("start_menu_power_btn")
                            ) {
                                Icon(Icons.Default.PowerSettingsNew, contentDescription = "Power menu", tint = UltronCrimson)
                            }
                            DropdownMenu(
                                expanded = showPowerMenu,
                                onDismissRequest = { showPowerMenu = false },
                                containerColor = tokens.surfaceElevated
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Return to Cockpit HUD", color = tokens.textPrimary) },
                                    leadingIcon = { Icon(Icons.Default.Home, null, tint = tokens.primary) },
                                    onClick = {
                                        showPowerMenu = false
                                        onDismiss()
                                        onExitToCockpit()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Lock Desktop (Minimize All)", color = tokens.textPrimary) },
                                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = tokens.secondary) },
                                    onClick = {
                                        showPowerMenu = false
                                        onDismiss()
                                        onLockDesktop()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Stop All Media & Services", color = UltronCrimson) },
                                    leadingIcon = { Icon(Icons.Default.PowerSettingsNew, null, tint = UltronCrimson) },
                                    onClick = {
                                        showPowerMenu = false
                                        onDismiss()
                                        onStopAllServices()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StartAppGridTile(
    app: InstalledAppInfo,
    isPinned: Boolean,
    iconPack: DesktopIconPackStyle,
    externalDisplays: List<ExternalDisplayInfo>,
    onLaunchFloating: () -> Unit,
    onLaunchFull: () -> Unit,
    onLaunchOnDisplay: (Int) -> Unit,
    onTogglePin: () -> Unit,
    onAddToDesktop: () -> Unit,
    onAppInfo: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    var showMenu by remember { mutableStateOf(false) }
    val iconShape = when (iconPack) {
        DesktopIconPackStyle.WINDOWS_FLUENT -> RoundedCornerShape(10.dp)
        DesktopIconPackStyle.MINIMAL_LINE -> RoundedCornerShape(16.dp)
        else -> RoundedCornerShape(12.dp)
    }
    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .combinedClickable(
                    onClick = onLaunchFloating,
                    onLongClick = { showMenu = true }
                )
                .pointerInput(app.packageName) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                showMenu = true
                            }
                        }
                    }
                },
            shape = iconShape,
            color = tokens.surfaceElevated.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = tokens.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            app.label.take(1).uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.primary
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    app.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
        AppActionDropdown(
            expanded = showMenu,
            isPinned = isPinned,
            externalDisplays = externalDisplays,
            onDismiss = { showMenu = false },
            onLaunchFloating = onLaunchFloating,
            onLaunchFull = onLaunchFull,
            onLaunchOnDisplay = onLaunchOnDisplay,
            onTogglePin = onTogglePin,
            onAddToDesktop = onAddToDesktop,
            onAppInfo = onAppInfo
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StartAppRow(
    app: InstalledAppInfo,
    isPinned: Boolean,
    externalDisplays: List<ExternalDisplayInfo>,
    onLaunchFloating: () -> Unit,
    onLaunchFull: () -> Unit,
    onLaunchOnDisplay: (Int) -> Unit,
    onTogglePin: () -> Unit,
    onAddToDesktop: () -> Unit,
    onAppInfo: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    var showMenu by remember { mutableStateOf(false) }
    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .combinedClickable(
                    onClick = onLaunchFloating,
                    onLongClick = { showMenu = true }
                )
                .pointerInput(app.packageName) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                showMenu = true
                            }
                        }
                    }
                },
            shape = RoundedCornerShape(8.dp),
            color = tokens.surfaceElevated.copy(alpha = 0.72f),
            border = BorderStroke(0.8.dp, tokens.border.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Apps, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${app.category.label} • ${if (app.supportsMultiWindowManifest) "Floating Ready" else "Android Activity"}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = tokens.textMuted, maxLines = 1)
                }
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options for ${app.label}", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
        AppActionDropdown(
            expanded = showMenu,
            isPinned = isPinned,
            externalDisplays = externalDisplays,
            onDismiss = { showMenu = false },
            onLaunchFloating = onLaunchFloating,
            onLaunchFull = onLaunchFull,
            onLaunchOnDisplay = onLaunchOnDisplay,
            onTogglePin = onTogglePin,
            onAddToDesktop = onAddToDesktop,
            onAppInfo = onAppInfo
        )
    }
}

@Composable
private fun AppActionDropdown(
    expanded: Boolean,
    isPinned: Boolean,
    externalDisplays: List<ExternalDisplayInfo>,
    onDismiss: () -> Unit,
    onLaunchFloating: () -> Unit,
    onLaunchFull: () -> Unit,
    onLaunchOnDisplay: (Int) -> Unit,
    onTogglePin: () -> Unit,
    onAddToDesktop: () -> Unit,
    onAppInfo: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Open Floating (Freeform)") },
            leadingIcon = { Icon(Icons.Default.OpenInNew, null) },
            onClick = { onDismiss(); onLaunchFloating() }
        )
        DropdownMenuItem(
            text = { Text("Open Fullscreen") },
            onClick = { onDismiss(); onLaunchFull() }
        )
        DropdownMenuItem(
            text = { Text(if (isPinned) "Unpin from Start" else "Pin to Start") },
            leadingIcon = { Icon(Icons.Default.PushPin, null) },
            onClick = { onDismiss(); onTogglePin() }
        )
        DropdownMenuItem(
            text = { Text("Add Shortcut to Desktop") },
            onClick = { onDismiss(); onAddToDesktop() }
        )
        externalDisplays.filter { !it.isInternal }.forEach { disp ->
            DropdownMenuItem(
                text = { Text("Open on ${disp.name} (${disp.resolutionLabel})") },
                leadingIcon = { Icon(Icons.Default.DesktopWindows, null) },
                onClick = { onDismiss(); onLaunchOnDisplay(disp.displayId) }
            )
        }
        DropdownMenuItem(
            text = { Text("App Info") },
            onClick = { onDismiss(); onAppInfo() }
        )
    }
}
