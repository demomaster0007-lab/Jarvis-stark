package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SportsEsports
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.engine.UltronFloatingWindowType
import com.example.engine.UltronPerformanceEngine
import com.example.engine.VoiceCoreState
import com.example.service.UltronBootReceiver
import com.example.ui.components.HudBackdrop
import com.example.ui.components.UltronAvatarCanvas
import com.example.ui.components.UltronBrandEmblem
import com.example.ui.components.UltronFloatingDesktopOverlay
import com.example.ui.components.UltronHexEmblemCanvas
import com.example.ui.components.UltronLogoState
import com.example.ui.components.UltronStartupLogoReveal
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.UltronAnimationIntensity
import com.example.ui.theme.UltronMotionConfig
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.ApiAccountsScreen
import com.example.ui.screens.AppLauncherScreen
import com.example.ui.screens.AssistantSetupWizardScreen
import com.example.ui.screens.AssistantToolsScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.CommandDeckScreen
import com.example.ui.screens.CommunicationHubScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.DesktopWorkspaceScreen
import com.example.ui.screens.DeveloperStudioScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.DiagnosticsCenterScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.KnowledgeBaseScreen
import com.example.ui.screens.MainCoreScreen
import com.example.ui.screens.MemoryCenterScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PrivacyCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartHomeScreen
import com.example.ui.screens.SystemMonitorScreen
import com.example.ui.screens.TaskManagerScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.screens.AboutSettingsScreen
import com.example.ui.screens.AccessibilitySettingsScreen
import com.example.ui.screens.AiModelsSettingsScreen
import com.example.ui.screens.BatteryPerformanceSettingsScreen
import com.example.ui.screens.GeneralSettingsScreen
import com.example.ui.screens.HelpFaqSettingsScreen
import com.example.ui.screens.LogsDiagnosticsSettingsScreen
import com.example.ui.screens.NotificationsSettingsScreen
import com.example.ui.screens.OnboardingWizardScreen
import com.example.ui.screens.PermissionsCenterScreen
import com.example.ui.screens.PrivacySecuritySettingsScreen
import com.example.ui.screens.ShortcutsSettingsScreen
import com.example.ui.screens.StorageSettingsScreen
import com.example.ui.screens.ChooseVoiceScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.VoiceInteractionScreen
import com.example.ui.screens.VoiceSpeechSettingsScreen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.animation.core.tween
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.JarvisTitanium
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import com.example.viewmodel.JarvisViewModel
import com.example.viewmodel.PendingSensitiveAction
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var vmRef: JarvisViewModel? = null
    private var currentOrientationMode: String = "PORTRAIT"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyOrientationMode(currentOrientationMode)

        // STEP 1: Configure Firebase App Check with launch intent before UI/ViewModels/Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        applyImmersiveMode(currentOrientationMode)
        requestHighestSupportedRefreshRate()

        val autoArmWake = intent?.getBooleanExtra(UltronBootReceiver.EXTRA_AUTO_ARM_WAKE, false) == true

        setContent {
            val vm: JarvisViewModel = viewModel()
            vmRef = vm
            val settings by vm.settings.collectAsStateWithLifecycle()
            val perfContext = LocalContext.current
            val perfEngine = remember { UltronPerformanceEngine(perfContext.applicationContext) }
            val perfSnapshot by perfEngine.snapshot.collectAsStateWithLifecycle()
            val openWindows by vm.floatingWindows.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(openWindows.size) {
                perfEngine.updateActiveWindowCount(openWindows.values.count { it.isOpen && !it.isMinimized })
            }

            DisposableEffect(lifecycleOwner, perfEngine) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> perfEngine.startFrameMonitoring()
                        Lifecycle.Event.ON_PAUSE -> perfEngine.stopFrameMonitoring()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    perfEngine.startFrameMonitoring()
                }
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    perfEngine.stopFrameMonitoring()
                }
            }

            val motionConfig = remember(
                settings.animationIntensity,
                settings.reducedMotion,
                settings.highContrastMode,
                settings.uiScale,
                settings.soundEffectsEnabled,
                perfSnapshot.thermalLevel,
                perfSnapshot.isLowMemory
            ) {
                UltronMotionConfig(
                    intensity = UltronAnimationIntensity.fromId(settings.animationIntensity),
                    reducedMotion = settings.reducedMotion,
                    thermalThrottled = UltronPerformanceEngine.shouldThrottleVisualEffects(
                        perfSnapshot.thermalLevel,
                        perfSnapshot.isLowMemory
                    ),
                    highContrast = settings.highContrastMode,
                    uiScale = settings.uiScale.coerceIn(0.85f, 1.20f),
                    soundEffectsEnabled = settings.soundEffectsEnabled
                )
            }

            val activeThemeSpec = remember(settings.hudTheme, settings.activeThemeJson, settings.customThemesJson) {
                val customs = UltronThemeSpec.deserializeList(settings.customThemesJson)
                if (settings.activeThemeJson.isNotBlank()) {
                    UltronThemeSpec.deserialize(settings.activeThemeJson, UltronThemeLibrary.resolveById(settings.hudTheme, customs))
                } else {
                    UltronThemeLibrary.resolveById(settings.hudTheme, customs)
                }
            }

            val initialIntent = intent
            LaunchedEffect(vm) {
                vm.handleIncomingIntent(initialIntent)
                val targetRoute = initialIntent?.getStringExtra(com.example.widget.UltronHomeWidgetProvider.EXTRA_LAUNCH_ROUTE)
                if (!targetRoute.isNullOrBlank() && targetRoute != "core") {
                    vm.navigateUltronScreen(targetRoute)
                }
            }
            LaunchedEffect(settings.orientationMode) {
                currentOrientationMode = settings.orientationMode
                applyOrientationMode(settings.orientationMode)
                applyImmersiveMode(settings.orientationMode)
            }

            CompositionLocalProvider(LocalUltronMotionConfig provides motionConfig) {
                JarvisTheme(
                    hudTheme = settings.hudTheme,
                    themeSpec = activeThemeSpec,
                    desktopFontId = settings.desktopFontId,
                    themeMode = settings.themeMode,
                    fontSizePreset = settings.fontSizePreset,
                    animationLevel = settings.animationLevel,
                    backgroundStyle = settings.backgroundStyle,
                    glassBlurEnabled = settings.glassBlurEnabled,
                    hapticsEnabled = settings.hapticsEnabled,
                    panelStyle = settings.panelStyle
                ) {
                    JarvisRootApp(
                        viewModel = vm,
                        performanceEngine = perfEngine,
                        autoArmWake = autoArmWake,
                        activeThemeSpec = activeThemeSpec,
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UltronBootReceiver.EXTRA_AUTO_ARM_WAKE, false)) {
            vmRef?.autoArmStandbyIfEligible()
        }
        vmRef?.handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        applyOrientationMode(currentOrientationMode)
        applyImmersiveMode(currentOrientationMode)
        vmRef?.refreshTelemetry()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode(currentOrientationMode)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val vm = vmRef
        if (vm != null && event.action == KeyEvent.ACTION_DOWN) {
            val matched = com.example.engine.UltronDesktopEngine.matchKeyEvent(event, vm.shortcutBindings.value)
            if (matched != null) {
                val desktops = vm.virtualDesktops.value
                when (matched) {
                    com.example.engine.DesktopShortcutAction.OPEN_UNIVERSAL_SEARCH -> {
                        vm.openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.OPEN_COMMAND_PALETTE -> {
                        vm.setCommandPaletteVisible(!vm.commandPaletteVisible.value)
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.OPEN_MEDIA_PLAYER -> {
                        vm.openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.OPEN_FILE_EXPLORER -> {
                        vm.openFloatingWindow(UltronFloatingWindowType.FILE_EXPLORER)
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.SHOW_SHORTCUT_GUIDE -> {
                        vm.openFloatingWindow(UltronFloatingWindowType.SHORTCUTS_GUIDE)
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.SHOW_DESKTOP_MINIMIZE_ALL -> {
                        vm.toggleMinimizeAllDesktopWindows()
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.DESKTOP_1,
                    com.example.engine.DesktopShortcutAction.DESKTOP_2,
                    com.example.engine.DesktopShortcutAction.DESKTOP_3,
                    com.example.engine.DesktopShortcutAction.DESKTOP_4 -> {
                        val idx = matched.ordinal - com.example.engine.DesktopShortcutAction.DESKTOP_1.ordinal
                        val targetId = desktops.getOrNull(idx)?.id ?: (idx + 1).toLong()
                        vm.switchVirtualDesktop(targetId)
                        vm.setActiveWorkspaceIndex(idx)
                        return true
                    }
                    com.example.engine.DesktopShortcutAction.DESKTOP_NEXT -> {
                        if (desktops.isNotEmpty()) {
                            val curIdx = desktops.indexOfFirst { it.id == vm.activeDesktopId.value }.coerceAtLeast(0)
                            val next = desktops[(curIdx + 1) % desktops.size]
                            vm.switchVirtualDesktop(next.id)
                            return true
                        }
                    }
                    com.example.engine.DesktopShortcutAction.DESKTOP_PREV -> {
                        if (desktops.isNotEmpty()) {
                            val curIdx = desktops.indexOfFirst { it.id == vm.activeDesktopId.value }.coerceAtLeast(0)
                            val prev = desktops[(curIdx - 1 + desktops.size) % desktops.size]
                            vm.switchVirtualDesktop(prev.id)
                            return true
                        }
                    }
                    com.example.engine.DesktopShortcutAction.SWITCH_NEXT_WINDOW -> {
                        val openList = vm.floatingWindows.value.values.filter { it.isOpen }.sortedBy { it.zOrder }
                        if (openList.size >= 2) {
                            vm.focusFloatingWindow(openList.first().type)
                            return true
                        }
                    }
                    com.example.engine.DesktopShortcutAction.MINIMIZE_ACTIVE_WINDOW -> {
                        if (vm.commandPaletteVisible.value) {
                            vm.setCommandPaletteVisible(false)
                            return true
                        }
                        val topVisible = vm.floatingWindows.value.values
                            .filter { it.isOpen && !it.isMinimized }
                            .maxByOrNull { it.zOrder }
                        if (topVisible != null) {
                            vm.minimizeFloatingWindow(topVisible.type)
                            return true
                        }
                    }
                    else -> Unit
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun applyOrientationMode(mode: String) {
        val target = when (mode.uppercase()) {
            "LANDSCAPE" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            "AUTO" -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != target) {
            requestedOrientation = target
        }
    }

    private fun applyImmersiveMode(mode: String) {
        runCatching {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (mode.equals("LANDSCAPE", ignoreCase = true)) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun requestHighestSupportedRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val currentDisplay = display ?: return
            val currentMode = currentDisplay.mode ?: return
            val bestMode = currentDisplay.supportedModes
                ?.filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                ?.maxByOrNull { it.refreshRate }
                ?: return
            if (bestMode.refreshRate > currentMode.refreshRate + 1f) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                window.attributes = attrs
            }
        }
    }
}

private data class PrimaryNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

// Flagship 5-tab bottom navigation: Home, Chat, Tools, Automation, Settings
private val primaryTabs = listOf(
    PrimaryNavTab("core", "Home", Icons.Default.Home),
    PrimaryNavTab("chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    PrimaryNavTab("assistant_tools", "Tools", Icons.Default.Build),
    PrimaryNavTab("automations", "Automation", Icons.Default.SmartToy),
    PrimaryNavTab("settings", "Settings", Icons.Default.Settings)
)

private val leftDockTabs = primaryTabs.take(2)
private val rightDockTabs = primaryTabs.drop(2)

@Composable
fun JarvisRootApp(
    viewModel: JarvisViewModel,
    performanceEngine: UltronPerformanceEngine? = null,
    autoArmWake: Boolean = false,
    activeThemeSpec: UltronThemeSpec = UltronThemeLibrary.ULTRON_SIGNATURE,
    onRequestPip: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "core"
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()

    val primaryRoutes = remember {
        setOf("core", "chat", "assistant_tools", "automations", "settings")
    }
    val showPrimaryNav = currentRoute in primaryRoutes
    var showBootSequence by remember { mutableStateOf(settings.cinematicStartup) }
    var showThemesDialog by remember { mutableStateOf(false) }
    var showPowerDialog by remember { mutableStateOf(false) }
    var onboardingChecked by remember { mutableStateOf(false) }
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isWakePrivacyMuted by viewModel.isWakePrivacyMuted.collectAsStateWithLifecycle()

    LaunchedEffect(autoArmWake) {
        if (autoArmWake) {
            viewModel.autoArmStandbyIfEligible()
        }
    }

    var bootNavApplied by remember { mutableStateOf(false) }
    LaunchedEffect(settings.bootIntoDesktop) {
        if (!bootNavApplied && settings.bootIntoDesktop) {
            bootNavApplied = true
            navController.navigate("desktop_workspace") { launchSingleTop = true }
        }
    }
    LaunchedEffect(showBootSequence, settings.onboardingCompleted) {
        if (!onboardingChecked && !showBootSequence && !settings.onboardingCompleted) {
            onboardingChecked = true
            navController.navigate("onboarding") { launchSingleTop = true }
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
            "action_themes" -> showThemesDialog = true
            "action_power" -> showPowerDialog = true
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
                        header = {
                            UltronBrandEmblem(
                                size = 34.dp,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                state = UltronLogoState.IDLE,
                                modifier = Modifier
                                    .padding(vertical = 6.dp)
                                    .clickable { navigatePrimary("core") }
                            )
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { handleRouteOrFloatingWindow(tab.route) },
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
                                leftTabs = leftDockTabs,
                                rightTabs = rightDockTabs,
                                currentRoute = currentRoute,
                                compactLandscape = compactLandscape,
                                onSelectTab = ::handleRouteOrFloatingWindow,
                                onCenterClick = { navController.navigate("deck") { launchSingleTop = true } }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        val animOff = settings.animationLevel.equals("OFF", true) || settings.reducedMotion
                        val navAnimMs = if (animOff) 0 else 220
                        NavHost(
                            navController = navController,
                            startDestination = "core",
                            enterTransition = { fadeIn(tween(navAnimMs)) },
                            exitTransition = { fadeOut(tween(navAnimMs)) },
                            popEnterTransition = { fadeIn(tween(navAnimMs)) },
                            popExitTransition = { fadeOut(tween(navAnimMs)) },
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
                                VoiceInteractionScreen(
                                    viewModel = viewModel,
                                    onClose = { navController.popBackStack() },
                                    onOpenChooseVoice = { navController.navigate("choose_voice") { launchSingleTop = true } }
                                )
                            }
                            composable("choose_voice") {
                                ChooseVoiceScreen(
                                    viewModel = viewModel,
                                    onDone = { navController.popBackStack() }
                                )
                            }
                            composable("vision") {
                                VisionScreen(viewModel = viewModel)
                            }
                            composable("system") {
                                SystemMonitorScreen(
                                    viewModel = viewModel,
                                    onOpenApiHub = { navController.navigate("api_accounts") { launchSingleTop = true } }
                                )
                            }
                            composable("api_accounts") {
                                ApiAccountsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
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
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { navigatePrimary("core") },
                                    onOpenAssistantSetup = { navController.navigate("assistant_setup") { launchSingleTop = true } },
                                    onNavigateSystemPage = { route -> navController.navigate(route) { launchSingleTop = true } }
                                )
                            }
                            composable("theme_studio") {
                                ThemeStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_general") {
                                GeneralSettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenThemeStudio = { navController.navigate("theme_studio") { launchSingleTop = true } }
                                )
                            }
                            composable("settings_voice") {
                                VoiceSpeechSettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenChooseVoice = { navController.navigate("choose_voice") { launchSingleTop = true } }
                                )
                            }
                            composable("settings_ai_models") {
                                AiModelsSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_permissions") {
                                PermissionsCenterScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_storage") {
                                StorageSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_battery") {
                                BatteryPerformanceSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_notifications") {
                                NotificationsSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_privacy") {
                                PrivacySecuritySettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_accessibility") {
                                AccessibilitySettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_shortcuts") {
                                ShortcutsSettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenChat = { navigatePrimary("chat") }
                                )
                            }
                            composable("settings_about") {
                                AboutSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings_help") {
                                HelpFaqSettingsScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenShortcuts = { navController.navigate("settings_shortcuts") { launchSingleTop = true } }
                                )
                            }
                            composable("settings_logs") {
                                LogsDiagnosticsSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("onboarding") {
                                OnboardingWizardScreen(
                                    viewModel = viewModel,
                                    onFinish = {
                                        navController.navigate("core") {
                                            popUpTo("core") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable("assistant_setup") {
                                AssistantSetupWizardScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("file_manager") {
                                FileManagerScreen(viewModel = viewModel, onBack = { navigatePrimary("core") })
                            }
                            composable("task_manager") {
                                TaskManagerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("desktop_workspace") {
                                DesktopWorkspaceScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onNavigate = ::handleRouteOrFloatingWindow
                                )
                            }
                            composable("developer_studio") {
                                DeveloperStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("diagnostics") {
                                DiagnosticsCenterScreen(
                                    viewModel = viewModel,
                                    performanceEngine = performanceEngine,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("knowledge_base") {
                                KnowledgeBaseScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("creative_studio") {
                                CreativeStudioScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("communication_hub") {
                                CommunicationHubScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("social_manager") {
                                com.example.ui.screens.SocialManagerScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("quick_tools") {
                                com.example.ui.screens.UltronQuickToolsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onInsertPromptToChat = { prompt ->
                                        viewModel.queuePromptDraft(prompt)
                                        navigatePrimary("chat")
                                    }
                                )
                            }
                        }

                        // Extended External Display Presentation Host
                        val extEnabled by viewModel.extendedDisplayEnabled.collectAsStateWithLifecycle()
                        val extTargetId by viewModel.extendedDisplayTargetId.collectAsStateWithLifecycle()
                        val extDesktops by viewModel.virtualDesktops.collectAsStateWithLifecycle()
                        val extActiveDesktopId by viewModel.activeDesktopId.collectAsStateWithLifecycle()
                        val extTelemetry by viewModel.telemetry.collectAsStateWithLifecycle()
                        val extWeather by viewModel.weatherReport.collectAsStateWithLifecycle()
                        val extOpenWindows by viewModel.floatingWindows.collectAsStateWithLifecycle()
                        val extReactor = remember(settings.arcReactorConfigJson) {
                            com.example.engine.ArcReactorConfig.deserialize(settings.arcReactorConfigJson)
                        }
                        com.example.ui.components.UltronExternalDisplayHost(
                            enabled = extEnabled,
                            targetDisplayId = extTargetId,
                            themeSpec = activeThemeSpec,
                            desktopFontId = settings.desktopFontId,
                            activeDesktopName = extDesktops.firstOrNull { it.id == extActiveDesktopId }?.name ?: "Main Command",
                            telemetry = extTelemetry,
                            weatherReport = extWeather,
                            reactorConfig = extReactor,
                            openWindowCount = extOpenWindows.values.count { it.isOpen && !it.isMinimized }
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
                            val bannerTokens = LocalUltronThemeTokens.current
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bannerTokens.surfaceElevated.copy(alpha = 0.96f),
                                border = BorderStroke(1.dp, bannerTokens.primary.copy(alpha = 0.72f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.clearBanner() }
                            ) {
                                Text(
                                    text = banner.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bannerTokens.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        // Skippable 7-stage ULTRON AI Brand Startup Reveal (plays once per launch)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showBootSequence,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            UltronStartupLogoReveal(
                                primaryColor = MaterialTheme.colorScheme.primary,
                                compactLandscape = compactLandscape,
                                onComplete = { showBootSequence = false },
                                onSkip = { showBootSequence = false }
                            )
                        }
                    }
                }
            }

            // Full-screen Floating Desktop Overlay (outside NavigationRail & Scaffold padding so windows drag to all screen edges)
            UltronFloatingDesktopOverlay(
                viewModel = viewModel,
                onRequestPip = onRequestPip,
                onOpenFilesRoute = { navigatePrimary("file_manager") }
            )

            // Floating Social Posting Checklist Overlay (Play-policy safe manual Post flow with Next Step voice guide)
            val socialPostingState by viewModel.socialPostingFlow.collectAsStateWithLifecycle()
            com.example.ui.components.SocialPostingChecklistOverlay(
                state = socialPostingState,
                onNextStepSpeak = { viewModel.speakNextSocialStep() },
                onMarkPosted = { url -> viewModel.markSocialPostDone(url) },
                onDismiss = { viewModel.dismissSocialPostingFlow() }
            )
        }
    }

    // Confirmation dialog for sensitive outbound actions and file deletions
    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingAction() },
            title = {
                Text(
                    when (action) {
                        is PendingSensitiveAction.DialCall -> "APPROVAL: Call"
                        is PendingSensitiveAction.SendSms -> "APPROVAL: SMS Draft"
                        is PendingSensitiveAction.OpenWhatsAppDraft -> "APPROVAL: WhatsApp Draft"
                        is PendingSensitiveAction.SendWhatsApp -> "APPROVAL: Send WhatsApp"
                        is PendingSensitiveAction.DraftEmail -> "APPROVAL: Email Draft"
                        is PendingSensitiveAction.SendGmail -> "APPROVAL: Send Gmail"
                        is PendingSensitiveAction.DeleteFile -> "APPROVAL: Delete File"
                    }
                )
            },
            text = {
                Text(
                    buildString {
                        append(
                            when (action) {
                                is PendingSensitiveAction.DialCall -> "Call ${action.target}? (Uses ACTION_CALL if permitted, otherwise ACTION_DIAL.)"
                                is PendingSensitiveAction.SendSms -> "Open SMS draft for ${action.recipient} (never auto-sends)?\n\"${action.body}\""
                                is PendingSensitiveAction.OpenWhatsAppDraft -> "Open wa.me draft for ${action.target} (never auto-sends)?\n\"${action.message}\""
                                is PendingSensitiveAction.SendWhatsApp -> "Send this WhatsApp message directly to ${action.target}?\n\"${action.message}\""
                                is PendingSensitiveAction.DraftEmail -> "Open email draft for ${action.recipient}\nSubject: ${action.subject}\n\n${action.body}"
                                is PendingSensitiveAction.SendGmail -> "Send this email via Gmail API?\nTo: ${action.recipient}\nSubject: ${action.subject}\n\n${action.body}"
                                is PendingSensitiveAction.DeleteFile -> "Delete \"${action.item.name}\"?"
                            }
                        )
                        append("\n\nSay \"haan\" / \"confirm\" or \"na\" / \"cancel\" — no tap required.")
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text(
                        text = when (action) {
                            is PendingSensitiveAction.DeleteFile -> "DELETE"
                            is PendingSensitiveAction.SendGmail, is PendingSensitiveAction.SendWhatsApp -> "SEND"
                            else -> "PROCEED"
                        },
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
    if (showThemesDialog) {
        val dlgTokens = LocalUltronThemeTokens.current
        AlertDialog(
            onDismissRequest = { showThemesDialog = false },
            containerColor = dlgTokens.surface,
            title = { Text("ULTRON HUD THEMES", color = dlgTokens.textPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("CYAN", "Electric Cyan (Default)", JarvisCyan),
                        Triple("CRIMSON", "Ultron Crimson", UltronCrimson),
                        Triple("AMBER", "Reactor Amber", JarvisAmber),
                        Triple("EMERALD", "Tactical Emerald", JarvisEmerald)
                    ).forEach { (id, label, color) ->
                        val active = settings.hudTheme.equals(id, ignoreCase = true)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    viewModel.updateSettings { it.copy(hudTheme = id) }
                                    showThemesDialog = false
                                }
                                .testTag("theme_pick_$id"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) color.copy(alpha = 0.20f) else dlgTokens.surfaceElevated.copy(alpha = 0.78f),
                            border = BorderStroke(1.2.dp, if (active) color else dlgTokens.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(label, color = dlgTokens.textPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                if (active) Text("ACTIVE", color = color, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showThemesDialog = false
                    navigatePrimary("settings")
                }) { Text("FULL SETTINGS", color = dlgTokens.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showThemesDialog = false }) { Text("CLOSE") }
            }
        )
    }

    if (showPowerDialog) {
        val dlgTokens = LocalUltronThemeTokens.current
        AlertDialog(
            onDismissRequest = { showPowerDialog = false },
            containerColor = dlgTokens.surface,
            title = { Text("POWER & STANDBY CONTROL", color = dlgTokens.textPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                viewModel.setWakeServiceEnabled(!isWakeServiceRunning)
                                showPowerDialog = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isWakeServiceRunning) UltronCrimson.copy(alpha = 0.16f) else JarvisEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, if (isWakeServiceRunning) UltronCrimson else JarvisEmerald)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                if (isWakeServiceRunning) "STOP ALWAYS-ON WAKE SERVICE" else "START ALWAYS-ON WAKE SERVICE",
                                color = dlgTokens.textPrimary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                viewModel.toggleWakePrivacyMute()
                                showPowerDialog = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = dlgTokens.surfaceElevated.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, dlgTokens.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                if (isWakePrivacyMuted) "UNMUTE MICROPHONE" else "PRIVACY MUTE MICROPHONE",
                                color = dlgTokens.textPrimary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                viewModel.stopSpeaking()
                                viewModel.mediaManager.stopAudio()
                                viewModel.mediaManager.stopVideo()
                                viewModel.closeAllFloatingWindows()
                                viewModel.showBanner("Stopped media & closed all floating windows.")
                                showPowerDialog = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = UltronCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.7f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("STOP ALL MEDIA & CLOSE WINDOWS", color = UltronCrimson, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPowerDialog = false }) { Text("DONE", color = dlgTokens.primary) }
            }
        )
    }

    val paletteVisible by viewModel.commandPaletteVisible.collectAsStateWithLifecycle()
    if (paletteVisible) {
        val dlgTokens = LocalUltronThemeTokens.current
        var quickCmd by remember { mutableStateOf("") }
        val quickRoutes = listOf(
            "Universal Search (Ctrl+F / Ctrl+Space)" to "universal_search",
            "Knowledge Base" to "knowledge_base",
            "Creative Studio (Gemini Art / Deck / SVG)" to "creative_studio",
            "Communication & Mail Hub" to "communication_hub",
            "Agents & Task Command Centre" to "task_manager",
            "Desktop Workspaces (Ctrl+1..4)" to "desktop_workspace",
            "Developer Studio & API Tester" to "developer_studio",
            "ULTRON Control Center (Mode A/B/C)" to "system",
            "API & Account Hub (OAuth 2.0 PKCE)" to "api_accounts",
            "Default Digital Assistant Setup Wizard" to "assistant_setup",
            "Security & Privacy Command Centre" to "privacy"
        )
        AlertDialog(
            onDismissRequest = { viewModel.setCommandPaletteVisible(false) },
            containerColor = dlgTokens.surface,
            title = { Text("ULTRON COMMAND & SHORTCUTS PALETTE", color = dlgTokens.textPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = quickCmd,
                        onValueChange = { quickCmd = it },
                        singleLine = true,
                        placeholder = { Text("Run any ULTRON command...", color = dlgTokens.textMuted) },
                        modifier = Modifier.fillMaxWidth().testTag("command_palette_input")
                    )
                    Text("SHORTCUTS: Ctrl+K Palette • Ctrl+Space Search • Ctrl+M Media • Alt+Tab Switch • Esc Minimize", style = MaterialTheme.typography.labelSmall, color = dlgTokens.textMuted)
                    quickRoutes.filter { quickCmd.isBlank() || it.first.contains(quickCmd, true) }.forEach { (label, route) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    viewModel.setCommandPaletteVisible(false)
                                    handleRouteOrFloatingWindow(route)
                                }
                                .testTag("palette_route_$route"),
                            shape = RoundedCornerShape(8.dp),
                            color = dlgTokens.surfaceElevated.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, dlgTokens.border)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                Text(label, color = dlgTokens.textPrimary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (quickCmd.isNotBlank()) {
                        viewModel.sendUserMessage(quickCmd)
                    }
                    viewModel.setCommandPaletteVisible(false)
                }) { Text("RUN", color = dlgTokens.primary) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setCommandPaletteVisible(false) }) { Text("CLOSE") }
            }
        )
    }
}

@Composable
private fun UltronBottomNavDock(
    leftTabs: List<PrimaryNavTab>,
    rightTabs: List<PrimaryNavTab>,
    currentRoute: String,
    compactLandscape: Boolean,
    onSelectTab: (String) -> Unit,
    onCenterClick: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val haptic = LocalHapticFeedback.current
    val allFive = remember(leftTabs, rightTabs) { (leftTabs + rightTabs).take(5) }
    Surface(
        color = tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.taskbarOpacity.coerceIn(0.86f, 0.99f) else 1f),
        border = BorderStroke(tokens.borderThickness.coerceAtMost(1.2.dp), tokens.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(tokens.border)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = if (compactLandscape) 4.dp else 6.dp)
                    .testTag("bottom_nav_dock"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                allFive.forEach { tab ->
                    DockTabItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        compactLandscape = compactLandscape,
                        activeAccent = tokens.primary,
                        onClick = {
                            if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab.route)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: PrimaryNavTab,
    selected: Boolean,
    compactLandscape: Boolean,
    activeAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        modifier = modifier
            .height(50.dp)
            .padding(horizontal = 2.dp)
            .clickable(onClick = onClick)
            .testTag("bottom_nav_${tab.route}"),
        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
        color = if (selected) activeAccent.copy(alpha = 0.16f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f)) else null
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = if (selected) activeAccent else tokens.textSecondary,
                modifier = Modifier.size(if (compactLandscape) 18.dp else 22.dp)
            )
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) activeAccent else tokens.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
