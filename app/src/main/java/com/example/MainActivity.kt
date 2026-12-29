package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.engine.UltronFloatingWindowType
import com.example.engine.VoiceCoreState
import com.example.service.UltronBootReceiver
import com.example.ui.components.HudBackdrop
import com.example.ui.components.UltronAvatarCanvas
import com.example.ui.components.UltronFloatingDesktopOverlay
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AppLauncherScreen
import com.example.ui.screens.AssistantToolsScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.CommandDeckScreen
import com.example.ui.screens.DesktopWorkspaceScreen
import com.example.ui.screens.DeveloperStudioScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.DiagnosticsCenterScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.MainCoreScreen
import com.example.ui.screens.MemoryCenterScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PrivacyCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartHomeScreen
import com.example.ui.screens.SystemMonitorScreen
import com.example.ui.screens.TaskManagerScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.screens.VoiceInteractionScreen
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.JarvisTitanium
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import com.example.viewmodel.PendingSensitiveAction
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var vmRef: JarvisViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        // STEP 1: Configure Firebase App Check with launch intent before UI/ViewModels/Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        applyImmersiveLandscapeMode()

        val autoArmWake = intent?.getBooleanExtra(UltronBootReceiver.EXTRA_AUTO_ARM_WAKE, false) == true

        setContent {
            val vm: JarvisViewModel = viewModel()
            vmRef = vm
            val settings by vm.settings.collectAsStateWithLifecycle()
            JarvisTheme(hudTheme = settings.hudTheme) {
                JarvisRootApp(
                    viewModel = vm,
                    autoArmWake = autoArmWake,
                    onRequestPip = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            runCatching {
                                enterPictureInPictureMode(
                                    PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                )
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UltronBootReceiver.EXTRA_AUTO_ARM_WAKE, false)) {
            vmRef?.autoArmStandbyIfEligible()
        }
    }

    override fun onResume() {
        super.onResume()
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        applyImmersiveLandscapeMode()
        vmRef?.refreshTelemetry()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveLandscapeMode()
        }
    }

    private fun applyImmersiveLandscapeMode() {
        runCatching {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private data class PrimaryNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val primaryTabs = listOf(
    PrimaryNavTab("core", "Home", Icons.Default.Home),
    PrimaryNavTab("chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    PrimaryNavTab("device_control", "Control", Icons.Default.Tune),
    PrimaryNavTab("app_launcher", "Apps", Icons.Default.Apps),
    PrimaryNavTab("file_manager", "Files", Icons.Default.FolderOpen),
    PrimaryNavTab("automations", "Auto", Icons.Default.AutoMode),
    PrimaryNavTab("memory_center", "Memory", Icons.Default.Memory),
    PrimaryNavTab("privacy", "Security", Icons.Default.Security),
    PrimaryNavTab("settings", "Settings", Icons.Default.Settings)
)

@Composable
fun JarvisRootApp(
    viewModel: JarvisViewModel,
    autoArmWake: Boolean = false,
    onRequestPip: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "core"
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()

    val primaryRoutes = remember { primaryTabs.map { it.route }.toSet() }
    val showPrimaryNav = currentRoute in primaryRoutes
    var showBootSequence by remember { mutableStateOf(settings.cinematicStartup) }

    LaunchedEffect(autoArmWake) {
        if (autoArmWake) {
            viewModel.autoArmStandbyIfEligible()
        }
    }

    LaunchedEffect(settings.cinematicStartup) {
        if (settings.cinematicStartup && showBootSequence) {
            delay(1100L)
            showBootSequence = false
        }
    }

    LaunchedEffect(banner) {
        if (banner != null) {
            delay(4200L)
            viewModel.clearBanner()
        }
    }

    fun navigatePrimary(route: String) {
        navController.navigate(route) {
            popUpTo("core") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun handleRouteOrFloatingWindow(route: String) {
        when (route) {
            "music_studio" -> viewModel.openFloatingWindow(UltronFloatingWindowType.AI_MUSIC_STUDIO)
            "media_player" -> viewModel.openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
            "video_player" -> viewModel.openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
            "universal_search" -> viewModel.openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
            "web_browser" -> viewModel.openInInternalBrowser("https://duckduckgo.com")
            in primaryRoutes -> navigatePrimary(route)
            else -> navController.navigate(route) { launchSingleTop = true }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.voiceNavigationEvents.collect { route ->
            handleRouteOrFloatingWindow(route)
        }
    }

    HudBackdrop(visualEffects = settings.visualEffects) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp && maxHeight >= 520.dp
            val compactLandscape = maxHeight < 520.dp
            val bootAvatarSize = if (compactLandscape) 120.dp else 188.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && showPrimaryNav) {
                    NavigationRail(
                        containerColor = JarvisTitanium.copy(alpha = 0.94f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigatePrimary(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(20.dp)) },
                                label = { Text(tab.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("rail_nav_${tab.route}"),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = JarvisArcWhite,
                                    unselectedIconColor = JarvisTextMuted,
                                    unselectedTextColor = JarvisTextMuted,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                )
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useRail && showPrimaryNav) {
                            UltronBottomNavDock(
                                tabs = primaryTabs,
                                currentRoute = currentRoute,
                                compactLandscape = compactLandscape,
                                onSelectTab = ::navigatePrimary
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = "core",
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable("core") {
                                MainCoreScreen(
                                    viewModel = viewModel,
                                    onOpenVoice = { navController.navigate("voice") },
                                    onOpenVision = { navController.navigate("vision") },
                                    onNavigate = ::handleRouteOrFloatingWindow
                                )
                            }
                            composable("chat") {
                                AiChatScreen(
                                    viewModel = viewModel,
                                    onOpenVoice = { navController.navigate("voice") },
                                    onOpenVision = { navController.navigate("vision") }
                                )
                            }
                            composable("voice") {
                                VoiceInteractionScreen(viewModel = viewModel)
                            }
                            composable("vision") {
                                VisionScreen(viewModel = viewModel)
                            }
                            composable("system") {
                                SystemMonitorScreen(viewModel = viewModel)
                            }
                            composable("deck") {
                                CommandDeckScreen(onNavigate = ::handleRouteOrFloatingWindow)
                            }
                            composable("device_control") {
                                DeviceControlScreen(viewModel = viewModel, onBack = { navigatePrimary("core") })
                            }
                            composable("app_launcher") {
                                AppLauncherScreen(viewModel = viewModel, onBack = { navigatePrimary("core") })
                            }
                            composable("memory_center") {
                                MemoryCenterScreen(
                                    viewModel = viewModel,
                                    onBack = { navigatePrimary("core") },
                                    onOpenCore = { navigatePrimary("core") }
                                )
                            }
                            composable("assistant_tools") {
                                AssistantToolsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("notifications") {
                                NotificationsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("smart_home") {
                                SmartHomeScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("automations") {
                                AutomationScreen(
                                    viewModel = viewModel,
                                    onBack = { navigatePrimary("core") },
                                    onOpenTaskManager = { navController.navigate("task_manager") }
                                )
                            }
                            composable("privacy") {
                                PrivacyCenterScreen(viewModel = viewModel, onBack = { navigatePrimary("core") })
                            }
                            composable("settings") {
                                SettingsScreen(viewModel = viewModel, onBack = { navigatePrimary("core") })
                            }
                            composable("file_manager") {
                                FileManagerScreen(viewModel = viewModel, onBack = { navigatePrimary("core") })
                            }
                            composable("task_manager") {
                                TaskManagerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("desktop_workspace") {
                                DesktopWorkspaceScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("developer_studio") {
                                DeveloperStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("diagnostics") {
                                DiagnosticsCenterScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                        }

                        // Persistent Multi-Window Floating Media, Video, Search & Browser Overlay
                        UltronFloatingDesktopOverlay(
                            viewModel = viewModel,
                            onRequestPip = onRequestPip,
                            onOpenFilesRoute = { navigatePrimary("file_manager") }
                        )

                        // Floating holographic status banner
                        androidx.compose.animation.AnimatedVisibility(
                            visible = banner != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = JarvisGlassStrong,
                                border = BorderStroke(1.dp, JarvisBorderBright),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.clearBanner() }
                            ) {
                                Text(
                                    text = banner.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisArcWhite,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        // Skippable Holographic Boot Sequence Overlay
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showBootSequence,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(JarvisVoid.copy(alpha = 0.96f))
                                    .clickable { showBootSequence = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    UltronAvatarCanvas(
                                        state = VoiceCoreState.THINKING,
                                        audioLevel = 0.45f,
                                        feminineProfile = settings.avatarStyle == "AVATAR_FEMALE",
                                        accentPrimary = MaterialTheme.colorScheme.primary,
                                        visualEffects = settings.visualEffects,
                                        modifier = Modifier.size(bootAvatarSize)
                                    )
                                    Text(
                                        text = "ULTRON NEURAL OS",
                                        style = (if (compactLandscape) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge)
                                            .copy(fontWeight = FontWeight.Bold),
                                        color = JarvisArcWhite
                                    )
                                    Text(
                                        text = "INITIALIZING AUTONOMOUS SUBSYSTEMS • TAP TO SKIP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog for sensitive outbound actions and file deletions
    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingAction() },
            title = {
                Text(
                    when (action) {
                        is PendingSensitiveAction.DialCall -> "Confirm Dialer Action"
                        is PendingSensitiveAction.SendSms -> "Confirm SMS Draft"
                        is PendingSensitiveAction.DraftEmail -> "Confirm Email Draft"
                        is PendingSensitiveAction.DeleteFile -> "Confirm File Deletion"
                    }
                )
            },
            text = {
                Text(
                    when (action) {
                        is PendingSensitiveAction.DialCall -> "Open the Android dialer for ${action.target}?"
                        is PendingSensitiveAction.SendSms -> "Open your messaging app with a draft to ${action.recipient}:\n\"${action.body}\""
                        is PendingSensitiveAction.DraftEmail -> "Open your email client for ${action.recipient}\nSubject: ${action.subject}\n\n${action.body}"
                        is PendingSensitiveAction.DeleteFile -> "Permanently delete \"${action.item.name}\"?"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text(
                        text = if (action is PendingSensitiveAction.DeleteFile) "DELETE" else "PROCEED",
                        color = if (action is PendingSensitiveAction.DeleteFile) UltronCrimson else MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingAction() }) {
                    Text("CANCEL")
                }
            }
        )
    }
}

@Composable
private fun UltronBottomNavDock(
    tabs: List<PrimaryNavTab>,
    currentRoute: String,
    compactLandscape: Boolean,
    onSelectTab: (String) -> Unit
) {
    val activeAccent = MaterialTheme.colorScheme.primary
    Surface(
        color = JarvisObsidian.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, JarvisBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, activeAccent, UltronCrimson.copy(alpha = 0.7f), activeAccent, Color.Transparent)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = if (compactLandscape) 3.dp else 6.dp)
                    .testTag("bottom_nav_dock"),
                horizontalArrangement = if (compactLandscape) Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val itemAccent = if (tab.route == "privacy" && selected) UltronCrimson else activeAccent
                    Surface(
                        modifier = Modifier
                            .widthIn(min = if (compactLandscape) 78.dp else 66.dp)
                            .height(if (compactLandscape) 48.dp else 54.dp)
                            .clickable { onSelectTab(tab.route) }
                            .testTag("bottom_nav_${tab.route}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) itemAccent.copy(alpha = 0.18f) else JarvisTitanium.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) itemAccent else Color.Transparent
                        )
                    ) {
                        if (compactLandscape) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) itemAccent else JarvisTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = tab.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) JarvisArcWhite else JarvisTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) itemAccent else JarvisTextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tab.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) JarvisArcWhite else JarvisTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
