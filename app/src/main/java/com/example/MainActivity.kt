package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.ui.components.HudBackdrop
import com.example.ui.screens.AppLauncherScreen
import com.example.ui.screens.AssistantToolsScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.CommandDeckScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.MainCoreScreen
import com.example.ui.screens.MemoryCenterScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PrivacyCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartHomeScreen
import com.example.ui.screens.SystemMonitorScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.screens.VoiceInteractionScreen
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.JarvisVoid
import com.example.viewmodel.JarvisViewModel
import com.example.viewmodel.PendingSensitiveAction
import kotlinx.coroutines.delay

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.ArcCoreCanvas
import com.example.engine.VoiceCoreState
import com.example.ui.screens.DesktopWorkspaceScreen
import com.example.ui.screens.DeveloperStudioScreen
import com.example.ui.screens.DiagnosticsCenterScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.TaskManagerScreen

import android.content.Intent
import com.example.service.UltronBootReceiver

class MainActivity : ComponentActivity() {
    private var vmRef: JarvisViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI/ViewModels/Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val autoArmWake = intent?.getBooleanExtra(UltronBootReceiver.EXTRA_AUTO_ARM_WAKE, false) == true

        setContent {
            val vm: JarvisViewModel = viewModel()
            vmRef = vm
            val settings by vm.settings.collectAsStateWithLifecycle()
            JarvisTheme(hudTheme = settings.hudTheme) {
                JarvisRootApp(vm, autoArmWake = autoArmWake)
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
}

private data class PrimaryNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val primaryTabs = listOf(
    PrimaryNavTab("core", "Core", Icons.Default.Radar),
    PrimaryNavTab("voice", "Voice", Icons.Default.GraphicEq),
    PrimaryNavTab("vision", "Vision", Icons.Default.CenterFocusStrong),
    PrimaryNavTab("system", "System", Icons.Default.MonitorHeart),
    PrimaryNavTab("deck", "Deck", Icons.Default.Apps)
)

@Composable
fun JarvisRootApp(
    viewModel: JarvisViewModel,
    autoArmWake: Boolean = false
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "core"
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()

    val showPrimaryNav = currentRoute in primaryTabs.map { it.route }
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

    HudBackdrop(visualEffects = settings.visualEffects) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && showPrimaryNav) {
                    NavigationRail(
                        containerColor = JarvisObsidian.copy(alpha = 0.92f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("core") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp)) },
                                label = { Text(tab.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = JarvisCyan,
                                    selectedTextColor = JarvisArcWhite,
                                    unselectedIconColor = JarvisTextMuted,
                                    unselectedTextColor = JarvisTextMuted,
                                    indicatorColor = JarvisCyan.copy(alpha = 0.16f)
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
                            NavigationBar(
                                containerColor = JarvisObsidian.copy(alpha = 0.95f),
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                primaryTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo("core") { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp)) },
                                        label = { Text(tab.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = JarvisCyan,
                                            selectedTextColor = JarvisArcWhite,
                                            unselectedIconColor = JarvisTextMuted,
                                            unselectedTextColor = JarvisTextMuted,
                                            indicatorColor = JarvisCyan.copy(alpha = 0.16f)
                                        )
                                    )
                                }
                            }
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
                                    onNavigate = { route -> navController.navigate(route) }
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
                                CommandDeckScreen(onNavigate = { route -> navController.navigate(route) })
                            }
                            composable("device_control") {
                                DeviceControlScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("app_launcher") {
                                AppLauncherScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("memory_center") {
                                MemoryCenterScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenCore = {
                                        navController.navigate("core") {
                                            popUpTo("core") { inclusive = true }
                                        }
                                    }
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
                                AutomationScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("privacy") {
                                PrivacyCenterScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("settings") {
                                SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }
                            composable("file_manager") {
                                FileManagerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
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
                                    ArcCoreCanvas(
                                        state = VoiceCoreState.THINKING,
                                        audioLevel = 0.45f,
                                        visualEffects = settings.visualEffects,
                                        modifier = Modifier.size(168.dp)
                                    )
                                    Text(
                                        text = "ULTRON NEURAL OS",
                                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                        color = JarvisArcWhite
                                    )
                                    Text(
                                        text = "INITIALIZING MULTI-AGENT SUBSYSTEMS • TAP TO SKIP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JarvisCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog for sensitive AI-initiated call/SMS/Email actions
    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingAction() },
            title = {
                Text(
                    when (action) {
                        is PendingSensitiveAction.DialCall -> "Confirm Dialer Action"
                        is PendingSensitiveAction.SendSms -> "Confirm SMS Draft"
                        is PendingSensitiveAction.DraftEmail -> "Confirm Email Draft"
                    }
                )
            },
            text = {
                Text(
                    when (action) {
                        is PendingSensitiveAction.DialCall -> "Open the Android dialer for ${action.target}?"
                        is PendingSensitiveAction.SendSms -> "Open your messaging app with a draft to ${action.recipient}:\n\"${action.body}\""
                        is PendingSensitiveAction.DraftEmail -> "Open your email client for ${action.recipient}\nSubject: ${action.subject}\n\n${action.body}"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text("PROCEED", color = JarvisCyan)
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
