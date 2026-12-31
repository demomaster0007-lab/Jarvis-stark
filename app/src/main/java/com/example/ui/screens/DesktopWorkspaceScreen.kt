package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DesktopItemEntity
import com.example.data.local.DesktopWidgetEntity
import com.example.data.local.VirtualDesktopEntity
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.engine.UltronFloatingWindowType
import com.example.ui.components.DesktopWidgetCard
import com.example.ui.components.DesktopWidgetPickerDialog
import com.example.ui.components.StartMenuLayoutMode
import com.example.ui.components.TaskbarPosition
import com.example.ui.components.TaskbarSizeMode
import com.example.ui.components.UltronArcReactorCanvas
import com.example.ui.components.UltronStartMenu
import com.example.ui.components.UltronTaskbar
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.theme.DesktopIconPackStyle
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

private val WALLPAPER_PRESETS = listOf(
    "COCKPIT_HUD" to "Cockpit HUD",
    "NEURAL_GRID" to "Neural Grid",
    "QUANTUM_NEBULA" to "Quantum Nebula",
    "OBSIDIAN_METAL" to "Obsidian Metal",
    "FLUENT_BLUE" to "Fluent Blue"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopWorkspaceScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = { onBack() }
) {
    val tokens = LocalUltronThemeTokens.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val desktops by viewModel.virtualDesktops.collectAsStateWithLifecycle()
    val allItems by viewModel.desktopItems.collectAsStateWithLifecycle()
    val allWidgets by viewModel.desktopWidgets.collectAsStateWithLifecycle()
    val activeDesktopId by viewModel.activeDesktopId.collectAsStateWithLifecycle()
    val floatingWindows by viewModel.floatingWindows.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val audioState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val notifs by viewModel.notificationsLog.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val weatherReport by viewModel.weatherReport.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val frequentApps by viewModel.frequentApps.collectAsStateWithLifecycle()
    val recentFiles by viewModel.fileHistory.collectAsStateWithLifecycle()
    val externalDisplays by viewModel.connectedDisplays.collectAsStateWithLifecycle()
    val clipboard by viewModel.desktopClipboard.collectAsStateWithLifecycle()

    var startMenuOpen by remember { mutableStateOf(false) }
    var editWidgetsMode by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showDesktopSwitcher by remember { mutableStateOf(false) }
    var showDesktopContextMenu by remember { mutableStateOf(false) }
    var showAddAppShortcutDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var openedFolder by remember { mutableStateOf<DesktopItemEntity?>(null) }
    var contextItem by remember { mutableStateOf<DesktopItemEntity?>(null) }
    var renameItem by remember { mutableStateOf<DesktopItemEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var lockOverlay by remember { mutableStateOf(false) }

    val currentDesktop = remember(desktops, activeDesktopId) {
        desktops.firstOrNull { it.id == activeDesktopId } ?: desktops.firstOrNull()
    }
    val effectiveDesktopId = currentDesktop?.id ?: activeDesktopId
    val topLevelItems = remember(allItems, effectiveDesktopId) {
        allItems.filter { it.desktopId == effectiveDesktopId && it.folderId == null }
            .sortedWith(compareBy<DesktopItemEntity> { it.gridCol }.thenBy { it.gridRow }.thenBy { it.id })
    }
    val desktopWidgets = remember(allWidgets, effectiveDesktopId) {
        allWidgets.filter { it.desktopId == effectiveDesktopId && it.isVisible }
    }
    val reactorConfig = remember(settings.arcReactorConfigJson) {
        ArcReactorConfig.deserialize(settings.arcReactorConfigJson)
    }
    val taskbarPosition = remember(settings.taskbarPosition) { TaskbarPosition.fromId(settings.taskbarPosition) }
    val taskbarSizeMode = remember(settings.taskbarSizeMode) { TaskbarSizeMode.fromId(settings.taskbarSizeMode) }
    val startMenuLayout = remember(settings.startMenuLayout) { StartMenuLayoutMode.fromId(settings.startMenuLayout) }
    val iconPack = remember(settings.iconPackStyle) { DesktopIconPackStyle.fromId(settings.iconPackStyle) }
    val pinnedWindowTypes = remember(settings.taskbarPinnedCsv) {
        settings.taskbarPinnedCsv.split(",")
            .mapNotNull { raw -> UltronFloatingWindowType.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } }
            .ifEmpty {
                listOf(
                    UltronFloatingWindowType.FILE_EXPLORER,
                    UltronFloatingWindowType.WEB_BROWSER,
                    UltronFloatingWindowType.AI_MUSIC_STUDIO,
                    UltronFloatingWindowType.UNIVERSAL_SEARCH,
                    UltronFloatingWindowType.SYSTEM_INFO
                )
            }
    }
    val startPinnedPackages = remember(settings.startMenuPinnedAppsCsv) {
        settings.startMenuPinnedAppsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    val iconTileSizeDp = remember(settings.desktopIconSize) {
        when (settings.desktopIconSize.uppercase()) {
            "SMALL" -> 76.dp
            "LARGE" -> 108.dp
            else -> 90.dp
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshExternalDisplays()
    }

    BackHandler(enabled = startMenuOpen || openedFolder != null || lockOverlay) {
        when {
            lockOverlay -> lockOverlay = false
            startMenuOpen -> startMenuOpen = false
            openedFolder != null -> openedFolder = null
        }
    }

    fun openDesktopItem(item: DesktopItemEntity) {
        when (item.kind.uppercase()) {
            "FOLDER" -> openedFolder = item
            "WINDOW_SHORTCUT" -> {
                val wType = UltronFloatingWindowType.entries.firstOrNull {
                    it.name.equals(item.targetRef, ignoreCase = true)
                }
                if (wType != null) viewModel.openFloatingWindow(wType)
            }
            "APP" -> {
                val app = installedApps.firstOrNull { it.packageName == item.targetRef }
                if (app != null) {
                    viewModel.launchAppInFloatingMode(app)
                } else {
                    val ok = viewModel.appLauncher.launchPackage(item.targetRef)
                    if (!ok) viewModel.showBanner("App not found: ${item.title}")
                }
            }
            "SYSTEM" -> {
                if (item.targetRef.startsWith("route:", ignoreCase = true)) {
                    val route = item.targetRef.removePrefix("route:").trim()
                    if (route.isNotBlank()) {
                        onNavigate(route)
                    } else {
                        viewModel.openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER)
                    }
                } else {
                    viewModel.openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER)
                }
            }
            else -> viewModel.openFloatingWindow(UltronFloatingWindowType.FILE_EXPLORER)
        }
    }

    fun togglePinTaskbar(type: UltronFloatingWindowType) {
        val mutable = pinnedWindowTypes.toMutableList()
        if (type in mutable) mutable.remove(type) else mutable.add(type)
        viewModel.updateSettings { it.copy(taskbarPinnedCsv = mutable.joinToString(",") { w -> w.name }) }
    }

    val wallpaperBrush = remember(currentDesktop?.wallpaperPreset, tokens.primary, tokens.background) {
        wallpaperBrushFor(currentDesktop?.wallpaperPreset ?: "COCKPIT_HUD", tokens.primary, tokens.background)
    }

    val taskbarComposable: @Composable () -> Unit = {
        UltronTaskbar(
            position = taskbarPosition,
            sizeMode = taskbarSizeMode,
            lightMode = settings.taskbarLightMode,
            autoHide = settings.taskbarAutoHide,
            startMenuOpen = startMenuOpen,
            iconPack = iconPack,
            pinnedWindowTypes = pinnedWindowTypes,
            openWindows = floatingWindows,
            virtualDesktops = desktops,
            activeDesktopId = effectiveDesktopId,
            telemetry = telemetry,
            audioState = audioState,
            unreadNotifCount = notifs.size,
            pendingNotes = notes,
            onToggleStartMenu = { startMenuOpen = !startMenuOpen },
            onOpenSearch = {
                startMenuOpen = false
                viewModel.openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
            },
            onOpenDesktopOverview = { showDesktopSwitcher = true },
            onSwitchDesktop = { viewModel.switchVirtualDesktop(it) },
            onClickWindowItem = { type ->
                startMenuOpen = false
                val existing = floatingWindows[type]
                if (existing?.isOpen == true && !existing.isMinimized) {
                    viewModel.minimizeFloatingWindow(type)
                } else {
                    viewModel.openFloatingWindow(type)
                }
            },
            onMinimizeWindow = { viewModel.minimizeFloatingWindow(it) },
            onCloseWindow = { viewModel.closeFloatingWindow(it) },
            onTogglePinTaskbar = ::togglePinTaskbar,
            onMoveWindowToDesktop = { type, destId -> viewModel.moveWindowToDesktop(type, destId) },
            onOpenNotifications = { viewModel.openFloatingWindow(UltronFloatingWindowType.NOTIFICATIONS_CENTER) },
            onOpenControlCenter = { viewModel.openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER) },
            onToggleAudioPlayPause = { viewModel.mediaManager.toggleAudioPlayPause() },
            onChangePosition = { pos -> viewModel.updateSettings { it.copy(taskbarPosition = pos.name) } },
            onChangeSizeMode = { sz -> viewModel.updateSettings { it.copy(taskbarSizeMode = sz.name) } },
            onToggleAutoHide = { viewModel.updateSettings { it.copy(taskbarAutoHide = !it.taskbarAutoHide) } },
            onToggleLightMode = { viewModel.updateSettings { it.copy(taskbarLightMode = !it.taskbarLightMode) } }
        )
    }

    val desktopCanvas: @Composable (Modifier) -> Unit = { canvasMod ->
        BoxWithConstraints(
            modifier = canvasMod
                .background(wallpaperBrush)
                .combinedClickable(
                    onClick = { if (startMenuOpen) startMenuOpen = false },
                    onLongClick = { showDesktopContextMenu = true }
                )
                .testTag("desktop_workspace_canvas")
        ) {
            val isWide = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Minimal Top Desktop Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.surface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, tokens.border),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { showDesktopSwitcher = true }
                            .testTag("desktop_switcher_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "Virtual Desktops", tint = tokens.primary, modifier = Modifier.size(16.dp))
                            Text(
                                currentDesktop?.name ?: "Main Command",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = UltronCrimson.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.activateUltronPrimeCinematicMode() }
                                .testTag("desktop_prime_mode_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("PRIME", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = JarvisTextPrimary)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.primary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.runDailyBriefing() }
                                .testTag("desktop_briefing_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("BRIEFING", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER) }
                                .testTag("desktop_access_hub_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ACCESS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = JarvisEmerald)
                            }
                        }
                        IconButton(onClick = { showWidgetPicker = true }, modifier = Modifier.testTag("desktop_add_widget_btn")) {
                            Icon(Icons.Default.Widgets, contentDescription = "Add widget", tint = tokens.primary)
                        }
                        IconButton(onClick = { editWidgetsMode = !editWidgetsMode }, modifier = Modifier.testTag("desktop_edit_widgets_btn")) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "Edit widgets",
                                tint = if (editWidgetsMode) JarvisAmber else tokens.textSecondary
                            )
                        }
                        IconButton(onClick = { showDesktopContextMenu = true }, modifier = Modifier.testTag("desktop_context_menu_btn")) {
                            Icon(Icons.Default.Add, contentDescription = "Desktop actions", tint = tokens.primary)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.surface.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onBack)
                                .testTag("desktop_exit_cockpit_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Home, contentDescription = "Exit to Cockpit", tint = tokens.primary, modifier = Modifier.size(16.dp))
                                Text("Cockpit", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                            }
                        }
                    }
                }

                // Desktop Icons + Widgets Split
                if (isWide) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = iconTileSizeDp),
                            modifier = Modifier.weight(1.55f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            items(topLevelItems, key = { it.id }) { item ->
                                DesktopIconTile(
                                    item = item,
                                    iconPack = iconPack,
                                    onClick = { openDesktopItem(item) },
                                    onLongClick = { contextItem = item }
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            desktopWidgets.forEach { w ->
                                DesktopWidgetCard(
                                    widget = w,
                                    telemetry = telemetry,
                                    weatherReport = weatherReport,
                                    pendingNotes = notes,
                                    reactorConfig = reactorConfig,
                                    editMode = editWidgetsMode,
                                    onRemove = { viewModel.removeDesktopWidget(w) },
                                    onToggleSize = { viewModel.toggleDesktopWidgetSize(w) },
                                    onQuickAiPrompt = { prompt -> viewModel.sendUserMessage(prompt) },
                                    onRefreshWeather = { viewModel.refreshWorldInfoWeather() },
                                    onOpenStorage = { viewModel.openFileExplorerWindow() },
                                    onOpenReactor = { viewModel.openFloatingWindow(UltronFloatingWindowType.SYSTEM_INFO) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = iconTileSizeDp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(topLevelItems, key = { it.id }) { item ->
                                DesktopIconTile(
                                    item = item,
                                    iconPack = iconPack,
                                    onClick = { openDesktopItem(item) },
                                    onLongClick = { contextItem = item }
                                )
                            }
                        }
                        if (desktopWidgets.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                desktopWidgets.forEach { w ->
                                    DesktopWidgetCard(
                                        widget = w,
                                        telemetry = telemetry,
                                        weatherReport = weatherReport,
                                        pendingNotes = notes,
                                        reactorConfig = reactorConfig,
                                        editMode = editWidgetsMode,
                                        onRemove = { viewModel.removeDesktopWidget(w) },
                                        onToggleSize = { viewModel.toggleDesktopWidgetSize(w) },
                                        onQuickAiPrompt = { prompt -> viewModel.sendUserMessage(prompt) },
                                        onRefreshWeather = { viewModel.refreshWorldInfoWeather() },
                                        onOpenStorage = { viewModel.openFileExplorerWindow() },
                                        onOpenReactor = { viewModel.openFloatingWindow(UltronFloatingWindowType.SYSTEM_INFO) },
                                        modifier = Modifier.width(240.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Desktop Context Menu Dropdown
            DropdownMenu(
                expanded = showDesktopContextMenu,
                onDismissRequest = { showDesktopContextMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("New Folder") },
                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; newFolderName = ""; showNewFolderDialog = true }
                )
                DropdownMenuItem(
                    text = { Text("Add App Shortcut") },
                    leadingIcon = { Icon(Icons.Default.Apps, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; showAddAppShortcutDialog = true }
                )
                DropdownMenuItem(
                    text = { Text("Add Desktop Widget") },
                    leadingIcon = { Icon(Icons.Default.Widgets, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; showWidgetPicker = true }
                )
                DropdownMenuItem(
                    text = { Text("Auto-Align Icons") },
                    leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; viewModel.autoAlignActiveDesktopIcons() }
                )
                if (clipboard != null) {
                    DropdownMenuItem(
                        text = { Text("Paste '${clipboard?.copiedTitle}'") },
                        leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                        onClick = { showDesktopContextMenu = false; viewModel.pasteDesktopClipboardToActiveDesktop() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Change Wallpaper") },
                    leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; showWallpaperDialog = true }
                )
                DropdownMenuItem(
                    text = { Text("Control Center") },
                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; viewModel.openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER) }
                )
                DropdownMenuItem(
                    text = { Text("Exit to Cockpit") },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                    onClick = { showDesktopContextMenu = false; onBack() }
                )
            }

            // Start Menu Overlay
            AnimatedVisibility(
                visible = startMenuOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(
                        when (taskbarPosition) {
                            TaskbarPosition.TOP -> Alignment.TopStart
                            TaskbarPosition.RIGHT -> Alignment.BottomEnd
                            else -> Alignment.BottomStart
                        }
                    )
                    .padding(12.dp)
            ) {
                UltronStartMenu(
                    layoutMode = startMenuLayout,
                    iconPack = iconPack,
                    userTitle = "COMMANDER",
                    installedApps = installedApps,
                    pinnedAppPackages = startPinnedPackages,
                    frequentApps = frequentApps,
                    recentFiles = recentFiles,
                    externalDisplays = externalDisplays,
                    onDismiss = { startMenuOpen = false },
                    onOpenWindow = { type ->
                        startMenuOpen = false
                        viewModel.openFloatingWindow(type)
                    },
                    onLaunchAppFloating = { app ->
                        startMenuOpen = false
                        viewModel.launchAppInFloatingMode(app)
                    },
                    onLaunchAppFull = { app ->
                        startMenuOpen = false
                        viewModel.launchApp(app)
                    },
                    onLaunchAppOnDisplay = { app, displayId ->
                        startMenuOpen = false
                        viewModel.launchAppOnExternalDisplay(app.packageName, displayId)
                    },
                    onTogglePinStart = { app ->
                        val next = if (app.packageName in startPinnedPackages) {
                            startPinnedPackages - app.packageName
                        } else {
                            startPinnedPackages + app.packageName
                        }
                        viewModel.updateSettings { it.copy(startMenuPinnedAppsCsv = next.joinToString(",")) }
                    },
                    onAddAppShortcutToDesktop = { app ->
                        viewModel.addDesktopShortcut(kind = "APP", title = app.label, targetRef = app.packageName)
                        startMenuOpen = false
                    },
                    onOpenAppInfo = { app ->
                        viewModel.appLauncher.openAppInfo(app.packageName)
                    },
                    onOpenFileExplorer = {
                        startMenuOpen = false
                        viewModel.openFileExplorerWindow()
                    },
                    onOpenSettings = {
                        startMenuOpen = false
                        viewModel.openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER)
                    },
                    onLockDesktop = {
                        startMenuOpen = false
                        lockOverlay = true
                    },
                    onExitToCockpit = {
                        startMenuOpen = false
                        onBack()
                    },
                    onStopAllServices = {
                        startMenuOpen = false
                        viewModel.stopAllBackgroundServices()
                    }
                )
            }

            // Cinematic Holographic Lock Screen Overlay
            if (lockOverlay) {
                var lockMillis by remember { mutableStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        lockMillis = System.currentTimeMillis()
                        delay(15_000L)
                    }
                }
                val lockTime = remember(lockMillis) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lockMillis)) }
                val lockDate = remember(lockMillis) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(lockMillis)) }
                Surface(
                    modifier = Modifier.fillMaxSize().clickable { lockOverlay = false }.testTag("desktop_lock_overlay"),
                    color = tokens.background.copy(alpha = 0.96f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UltronArcReactorCanvas(
                            config = reactorConfig,
                            powerState = ArcReactorPowerState.STANDBY,
                            audioLevel = 0.14f,
                            modifier = Modifier.size(116.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            lockTime,
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            lockDate.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.primary
                        )
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = tokens.surfaceElevated.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                "${tokens.spec.name.uppercase()} • TAP ANYWHERE TO RESUME",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Dock Taskbar according to user preference
    when (taskbarPosition) {
        TaskbarPosition.TOP -> Column(Modifier.fillMaxSize()) {
            taskbarComposable()
            desktopCanvas(Modifier.weight(1f).fillMaxWidth())
        }
        TaskbarPosition.BOTTOM -> Column(Modifier.fillMaxSize()) {
            desktopCanvas(Modifier.weight(1f).fillMaxWidth())
            taskbarComposable()
        }
        TaskbarPosition.LEFT -> Row(Modifier.fillMaxSize()) {
            taskbarComposable()
            desktopCanvas(Modifier.weight(1f).fillMaxHeight())
        }
        TaskbarPosition.RIGHT -> Row(Modifier.fillMaxSize()) {
            desktopCanvas(Modifier.weight(1f).fillMaxHeight())
            taskbarComposable()
        }
    }

    // Folder Popup Dialog
    openedFolder?.let { folder ->
        val children = allItems.filter { it.folderId == folder.id }
        AlertDialog(
            onDismissRequest = { openedFolder = null },
            containerColor = JarvisTitanium,
            title = { Text(folder.title, color = JarvisTextPrimary) },
            text = {
                if (children.isEmpty()) {
                    Text("This folder is empty.", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 84.dp),
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(children, key = { it.id }) { child ->
                            DesktopIconTile(
                                item = child,
                                iconPack = iconPack,
                                onClick = {
                                    openedFolder = null
                                    openDesktopItem(child)
                                },
                                onLongClick = { contextItem = child }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { openedFolder = null }) { Text("Close") } }
        )
    }

    // Item Context Menu Dialog
    contextItem?.let { item ->
        AlertDialog(
            onDismissRequest = { contextItem = null },
            containerColor = JarvisTitanium,
            title = { Text(item.title, color = JarvisTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { contextItem = null; openDesktopItem(item) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Open") }
                    OutlinedButton(
                        onClick = { renameItem = item; renameText = item.title; contextItem = null },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rename")
                    }
                    OutlinedButton(
                        onClick = { viewModel.copyDesktopItem(item); contextItem = null },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        onClick = { viewModel.cutDesktopItem(item); contextItem = null },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cut")
                    }
                    Text("Grid Position (${item.gridCol}, ${item.gridRow})", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                val nextCol = (item.gridCol - 1).coerceAtLeast(0)
                                viewModel.moveDesktopItemGrid(item.id, nextCol, item.gridRow)
                                contextItem = item.copy(gridCol = nextCol)
                            },
                            label = { Text("← Left") },
                            modifier = Modifier.height(48.dp)
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val nextCol = (item.gridCol + 1).coerceAtMost(5)
                                viewModel.moveDesktopItemGrid(item.id, nextCol, item.gridRow)
                                contextItem = item.copy(gridCol = nextCol)
                            },
                            label = { Text("Right →") },
                            modifier = Modifier.height(48.dp)
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val nextRow = (item.gridRow - 1).coerceAtLeast(0)
                                viewModel.moveDesktopItemGrid(item.id, item.gridCol, nextRow)
                                contextItem = item.copy(gridRow = nextRow)
                            },
                            label = { Text("↑ Up") },
                            modifier = Modifier.height(48.dp)
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val nextRow = (item.gridRow + 1).coerceAtMost(5)
                                viewModel.moveDesktopItemGrid(item.id, item.gridCol, nextRow)
                                contextItem = item.copy(gridRow = nextRow)
                            },
                            label = { Text("↓ Down") },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                    Text("Move to Desktop", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        desktops.filter { it.id != effectiveDesktopId }.forEach { d ->
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.moveDesktopItemToDesktop(item.id, d.id); contextItem = null },
                                label = { Text(d.name) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.deleteDesktopItem(item); contextItem = null },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = UltronCrimson, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete", color = UltronCrimson)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { contextItem = null }) { Text("Close") } }
        )
    }

    // Rename Item Dialog
    renameItem?.let { item ->
        AlertDialog(
            onDismissRequest = { renameItem = null },
            containerColor = JarvisTitanium,
            title = { Text("Rename Shortcut", color = JarvisTextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameDesktopItem(item.id, renameText)
                    renameItem = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameItem = null }) { Text("Cancel") } }
        )
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = JarvisTitanium,
            title = { Text("New Desktop Folder", color = JarvisTextPrimary) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("desktop_new_folder_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createDesktopFolder(newFolderName.ifBlank { "New Folder" }, effectiveDesktopId)
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    // Widget Picker Dialog
    if (showWidgetPicker) {
        DesktopWidgetPickerDialog(
            onDismiss = { showWidgetPicker = false },
            onAddWidget = { viewModel.addDesktopWidget(it) }
        )
    }

    // Wallpaper Picker Dialog
    if (showWallpaperDialog && currentDesktop != null) {
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            containerColor = JarvisTitanium,
            title = { Text("Wallpaper for ${currentDesktop.name}", color = JarvisTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WALLPAPER_PRESETS.forEach { (id, label) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (currentDesktop.wallpaperPreset == id) tokens.primary.copy(alpha = 0.2f) else JarvisObsidian,
                            border = BorderStroke(1.dp, if (currentDesktop.wallpaperPreset == id) tokens.primary else tokens.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    viewModel.setDesktopWallpaper(currentDesktop.id, id)
                                    showWallpaperDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, color = JarvisTextPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWallpaperDialog = false }) { Text("Close") } }
        )
    }

    // Add App Shortcut Dialog
    if (showAddAppShortcutDialog) {
        AlertDialog(
            onDismissRequest = { showAddAppShortcutDialog = false },
            containerColor = JarvisTitanium,
            title = { Text("Add App Shortcut", color = JarvisTextPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(installedApps.take(40), key = { it.packageName }) { app ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisObsidian,
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.addDesktopShortcut("APP", app.label, app.packageName)
                                    showAddAppShortcutDialog = false
                                }
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(app.label, color = JarvisTextPrimary, style = MaterialTheme.typography.bodySmall)
                                Text(app.packageName, color = JarvisTextMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddAppShortcutDialog = false }) { Text("Close") } }
        )
    }

    // Virtual Desktop Overview / Switcher Dialog
    if (showDesktopSwitcher) {
        VirtualDesktopOverviewDialog(
            desktops = desktops,
            activeDesktopId = effectiveDesktopId,
            onDismiss = { showDesktopSwitcher = false },
            onSwitch = { viewModel.switchVirtualDesktop(it); showDesktopSwitcher = false },
            onCreate = { name -> viewModel.createVirtualDesktop(name) },
            onRename = { id, name -> viewModel.renameVirtualDesktop(id, name) },
            onDelete = { viewModel.deleteVirtualDesktop(it) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopIconTile(
    item: DesktopItemEntity,
    iconPack: DesktopIconPackStyle,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val tint = Color(item.iconTintHex)
    val iconShape = when (iconPack) {
        DesktopIconPackStyle.WINDOWS_FLUENT -> RoundedCornerShape(10.dp)
        DesktopIconPackStyle.MINIMAL_LINE -> CircleShape
        DesktopIconPackStyle.METALLIC_MONO -> RoundedCornerShape(6.dp)
        DesktopIconPackStyle.ULTRON_HOLO -> RoundedCornerShape(12.dp)
    }
    Column(
        modifier = Modifier
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp)
            .testTag("desktop_icon_${item.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = iconShape,
            color = tokens.surface.copy(alpha = 0.84f),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = desktopIconFor(item),
                    contentDescription = item.title,
                    tint = if (iconPack == DesktopIconPackStyle.METALLIC_MONO) tokens.textPrimary else tint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            item.title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = JarvisTextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VirtualDesktopOverviewDialog(
    desktops: List<VirtualDesktopEntity>,
    activeDesktopId: Long,
    onDismiss: () -> Unit,
    onSwitch: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    var newName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<VirtualDesktopEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JarvisTitanium,
        title = { Text("Virtual Desktops (${desktops.size})", color = JarvisTextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                desktops.forEach { d ->
                    val isActive = d.id == activeDesktopId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) tokens.primary.copy(alpha = 0.18f) else JarvisObsidian,
                        border = BorderStroke(1.dp, if (isActive) tokens.primary else tokens.border),
                        modifier = Modifier.fillMaxWidth().clickable { onSwitch(d.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(d.name, color = JarvisTextPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(d.wallpaperPreset, color = JarvisTextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                            Row {
                                IconButton(onClick = { renameTarget = d; renameText = d.name }) {
                                    Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename desktop", tint = tokens.primary, modifier = Modifier.size(18.dp))
                                }
                                if (desktops.size > 1) {
                                    IconButton(onClick = { onDelete(d.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete desktop", tint = UltronCrimson, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("New desktop name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tokens.primary,
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary
                        )
                    )
                    Button(
                        onClick = {
                            onCreate(newName.ifBlank { "Desktop ${desktops.size + 1}" })
                            newName = ""
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Add") }
                }
                renameTarget?.let { target ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            label = { Text("Rename ${target.name}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisAmber,
                                focusedTextColor = JarvisTextPrimary,
                                unfocusedTextColor = JarvisTextPrimary
                            )
                        )
                        Button(
                            onClick = {
                                onRename(target.id, renameText)
                                renameTarget = null
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Save") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun desktopIconFor(item: DesktopItemEntity): ImageVector {
    if (item.kind.equals("FOLDER", ignoreCase = true)) return Icons.Default.Folder
    return when (item.targetRef.uppercase()) {
        UltronFloatingWindowType.FILE_EXPLORER.name -> Icons.Default.FolderOpen
        UltronFloatingWindowType.WEB_BROWSER.name -> Icons.Default.Public
        UltronFloatingWindowType.UNIVERSAL_SEARCH.name -> Icons.Default.Search
        UltronFloatingWindowType.AI_MUSIC_STUDIO.name,
        UltronFloatingWindowType.MEDIA_PLAYER.name -> Icons.Default.LibraryMusic
        UltronFloatingWindowType.VIDEO_PLAYER.name -> Icons.Default.SmartDisplay
        UltronFloatingWindowType.DESKTOP_CONTROL_CENTER.name -> Icons.Default.Tune
        UltronFloatingWindowType.NOTIFICATIONS_CENTER.name -> Icons.Default.Notifications
        UltronFloatingWindowType.SHORTCUTS_GUIDE.name -> Icons.Default.Keyboard
        UltronFloatingWindowType.EXTERNAL_DISPLAY.name -> Icons.Default.Cast
        UltronFloatingWindowType.SYSTEM_INFO.name -> Icons.Default.Memory
        "ROUTE:APP_LAUNCHER" -> Icons.Default.Apps
        "ROUTE:CHAT" -> Icons.Default.Chat
        else -> Icons.Default.DesktopWindows
    }
}

private fun wallpaperBrushFor(preset: String, accent: Color, base: Color): Brush = when (preset.uppercase()) {
    "NEURAL_GRID" -> Brush.verticalGradient(listOf(Color(0xFF06111F), Color(0xFF0C2036), base))
    "QUANTUM_NEBULA" -> Brush.linearGradient(listOf(Color(0xFF140B29), Color(0xFF0A1D37), accent.copy(alpha = 0.25f)))
    "OBSIDIAN_METAL" -> Brush.verticalGradient(listOf(Color(0xFF111317), Color(0xFF1D222B), Color(0xFF0B0D10)))
    "FLUENT_BLUE" -> Brush.linearGradient(listOf(Color(0xFF0E2954), Color(0xFF1F6E8C), Color(0xFF0A182B)))
    else -> Brush.linearGradient(listOf(Color(0xFF040A14), Color(0xFF0B1C2E), accent.copy(alpha = 0.16f)))
}
