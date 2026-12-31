package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.engine.UltronAssistantRoleHelper
import com.example.service.UltronFloatingAvatarService
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.UltronArcReactorCanvas
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

private data class WizardStepMeta(
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    val optional: Boolean,
    val completed: Boolean
)

@Composable
fun AssistantSetupWizardScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tokens = LocalUltronThemeTokens.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val hasBnInVoice by viewModel.voiceEngine.hasBnInVoice.collectAsStateWithLifecycle()
    val hasHiInVoice by viewModel.voiceEngine.hasHiInVoice.collectAsStateWithLifecycle()

    var refreshTick by remember { mutableIntStateOf(0) }
    var currentStep by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.voiceEngine.refreshVoices()
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val readiness = remember(refreshTick, wakeRunning) {
        UltronAssistantRoleHelper.snapshot(context)
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshTick++
        if (!UltronAssistantRoleHelper.isDefaultDigitalAssistant(context)) {
            UltronAssistantRoleHelper.openDefaultAssistantSettings(context)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        if (granted) {
            viewModel.showBanner("Microphone permission granted for ULTRON voice.")
        } else {
            viewModel.showBanner("Microphone denied — you can still type commands anytime.")
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshTick++
    }

    val genericPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshTick++
    }

    val mediaPermsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
    }

    val reactorConfig = remember(settings.arcReactorConfigJson) {
        ArcReactorConfig.deserialize(settings.arcReactorConfigJson)
    }

    val steps = listOf(
        WizardStepMeta(
            title = "Default Digital Assistant",
            shortTitle = "Assistant",
            icon = Icons.Default.SettingsVoice,
            optional = false,
            completed = readiness.isDefaultAssistant
        ),
        WizardStepMeta(
            title = "Microphone & Wake Phrase",
            shortTitle = "Mic & Wake",
            icon = Icons.Default.Mic,
            optional = false,
            completed = readiness.hasMicPermission
        ),
        WizardStepMeta(
            title = "Alerts & Notification Access",
            shortTitle = "Alerts",
            icon = Icons.Default.NotificationsActive,
            optional = true,
            completed = readiness.hasPostNotifications && readiness.hasNotificationListener
        ),
        WizardStepMeta(
            title = "Floating Overlay",
            shortTitle = "Overlay",
            icon = Icons.Default.Layers,
            optional = true,
            completed = readiness.hasOverlayPermission
        ),
        WizardStepMeta(
            title = "Screen Context & Accessibility",
            shortTitle = "Context",
            icon = Icons.Default.AccessibilityNew,
            optional = true,
            completed = settings.assistantAllowScreenContext || readiness.hasAccessibility
        ),
        WizardStepMeta(
            title = "Battery & ${readiness.oemBrandLabel}",
            shortTitle = "Battery",
            icon = Icons.Default.BatteryChargingFull,
            optional = true,
            completed = readiness.isIgnoringBatteryOptimizations
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("assistant_setup_wizard_root"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                HudSubScreenHeader(
                    title = "Digital Assistant Setup",
                    subtitle = "${readiness.fullReadyCount}/${readiness.fullTotalCount} capabilities ready • Android API ${readiness.androidApiLevel} • ${readiness.oemBrandLabel}",
                    onBack = onBack
                )
            }
            IconButton(
                onClick = { refreshTick++ },
                modifier = Modifier.testTag("wizard_refresh_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh setup status",
                    tint = tokens.primary
                )
            }
        }

        // Top Stepper Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            steps.forEachIndexed { idx, step ->
                val selected = idx == currentStep
                val chipColor = when {
                    selected -> tokens.primary
                    step.completed -> JarvisEmerald
                    else -> tokens.border
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated.copy(alpha = 0.8f),
                    border = BorderStroke(1.2.dp, chipColor),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { currentStep = idx }
                        .testTag("wizard_step_tab_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (step.completed) Icons.Default.CheckCircle else step.icon,
                            contentDescription = step.title,
                            tint = if (step.completed) JarvisEmerald else if (selected) tokens.primary else tokens.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${idx + 1}. ${step.shortTitle}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) tokens.textPrimary else tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Main Scrollable Step Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Live Arc Reactor Summary Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tokens.surfaceElevated.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(tokens.primary.copy(alpha = 0.14f), tokens.surface.copy(alpha = 0.02f))
                            )
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UltronArcReactorCanvas(
                        config = reactorConfig,
                        powerState = if (readiness.isDefaultAssistant) ArcReactorPowerState.ACTIVE else ArcReactorPowerState.STANDBY,
                        modifier = Modifier.size(56.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (readiness.isDefaultAssistant) {
                                "ULTRON IS YOUR DEFAULT DIGITAL ASSISTANT"
                            } else {
                                "SELECT ULTRON AS DEFAULT ASSISTANT"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (readiness.isDefaultAssistant) JarvisEmerald else tokens.textPrimary
                        )
                        Text(
                            text = "Essential: ${readiness.essentialReadyCount}/${readiness.essentialTotalCount} • Service bound: ${if (readiness.isVoiceInteractionServiceBound) "YES" else "Pending selection"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                    StatusPill(
                        label = if (readiness.isDefaultAssistant) "ACTIVE" else "SETUP",
                        positive = readiness.isDefaultAssistant
                    )
                }
            }

            // TTS Voice Check Card (bn-IN / hi-IN)
            val missingVoices = buildList {
                if (!hasBnInVoice) add("bn-IN")
                if (!hasHiInVoice) add("hi-IN")
            }
            HudGlassCard(modifier = Modifier.fillMaxWidth().testTag("wizard_tts_check_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Voice Output (TTS) Check",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = if (missingVoices.isEmpty()) {
                                "Bangla (bn-IN) & Hindi (hi-IN) voices ready."
                            } else {
                                "Missing voice data: ${missingVoices.joinToString(", ")}. Download in TTS Settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                    if (missingVoices.isEmpty()) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Bangla and Hindi TTS voices installed",
                            tint = JarvisEmerald,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        OutlinedButton(
                            onClick = { UltronAssistantRoleHelper.openTtsSettings(context) },
                            modifier = Modifier.height(48.dp).testTag("wizard_open_tts_settings_btn")
                        ) {
                            Text("OPEN TTS", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Complete Permissions & Special Access Checklist (green tick when granted, re-checks on resume)
            HudGlassCard(modifier = Modifier.fillMaxWidth().testTag("wizard_all_permissions_card")) {
                Text(
                    text = "FULL SETUP CHECKLIST (${readiness.fullReadyCount}/${readiness.fullTotalCount})",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
                    color = tokens.primary
                )
                Text(
                    text = if (readiness.missingLabels.isEmpty()) {
                        "All permissions & special access granted."
                    } else {
                        "Missing: ${readiness.missingLabels.joinToString(", ")}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChecklistRow("Default Digital Assistant", "RoleManager / Digital Assistant app", readiness.isDefaultAssistant, "wizard_chk_assistant") {
                        val roleIntent = UltronAssistantRoleHelper.createRoleRequestIntent(context)
                        if (roleIntent != null) {
                            runCatching { roleLauncher.launch(roleIntent) }.onFailure {
                                UltronAssistantRoleHelper.openDefaultAssistantSettings(context)
                            }
                        } else {
                            UltronAssistantRoleHelper.openDefaultAssistantSettings(context)
                        }
                    }
                    ChecklistRow("Mic (RECORD_AUDIO)", "Voice commands & Hey Ultron", readiness.hasMicPermission, "wizard_chk_mic") {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    ChecklistRow("Phone (CALL_PHONE)", "Direct phone calls", readiness.hasPhonePermission, "wizard_chk_phone") {
                        genericPermLauncher.launch(Manifest.permission.CALL_PHONE)
                    }
                    ChecklistRow("Contacts (READ_CONTACTS)", "Call & SMS by contact name", readiness.hasContactsPermission, "wizard_chk_contacts") {
                        genericPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                    ChecklistRow("SMS (SEND_SMS)", "SMS control with approval", readiness.hasSmsPermission, "wizard_chk_sms") {
                        genericPermLauncher.launch(Manifest.permission.SEND_SMS)
                    }
                    ChecklistRow("Camera (CAMERA)", "Torch & take photo", readiness.hasCameraPermission, "wizard_chk_camera") {
                        genericPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                    ChecklistRow("Media / Storage", "Find & play local videos/audio", readiness.hasMediaStoragePermission, "wizard_chk_media") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            mediaPermsLauncher.launch(arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO))
                        } else {
                            mediaPermsLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                        }
                    }
                    ChecklistRow("Notifications", "Standby alert & reminders", readiness.hasPostNotifications, "wizard_chk_notif") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            UltronAssistantRoleHelper.openAppDetailsSettings(context)
                        }
                    }
                    ChecklistRow("Modify System Settings", "Change screen brightness", readiness.hasWriteSettings, "wizard_chk_write_settings") {
                        UltronAssistantRoleHelper.openWriteSettings(context)
                    }
                    ChecklistRow("Notification Access", "Read incoming alerts", readiness.hasNotificationListener, "wizard_chk_notif_access") {
                        UltronAssistantRoleHelper.openNotificationListenerSettings(context)
                    }
                    ChecklistRow("Accessibility (Ultron UI Automation)", "Open/verify apps & UI control", readiness.hasAccessibility, "wizard_chk_a11y") {
                        UltronAssistantRoleHelper.openAccessibilitySettings(context)
                    }
                    ChecklistRow("Display Over Other Apps", "Floating arc-reactor orb", readiness.hasOverlayPermission, "wizard_chk_overlay") {
                        UltronAssistantRoleHelper.openOverlaySettings(context)
                    }
                    ChecklistRow("Ignore Battery Optimization", "Keep Hey Ultron alive", readiness.isIgnoringBatteryOptimizations, "wizard_chk_battery") {
                        UltronAssistantRoleHelper.openBatteryOptimizationSettings(context)
                    }
                }
            }

            when (currentStep) {
                0 -> {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        StepHeading(
                            stepLabel = "STEP 1 OF 6 • RECOMMENDED",
                            title = "Set ULTRON as Default Digital Assistant",
                            detail = "Registers ULTRON via Android's official VoiceInteractionService API so you can replace Google Gemini/Assistant inside Settings → Default Apps → Digital Assistant App."
                        )
                        Spacer(Modifier.height(10.dp))
                        BulletNote("Power-button long-press, corner-swipe, and home-button long-press launch ULTRON's floating Arc Reactor overlay.")
                        BulletNote("Works directly on Android 10–15 including ${readiness.oemBrandLabel}.")
                        BulletNote("You can switch back to another assistant anytime in Android Settings.")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val roleIntent = UltronAssistantRoleHelper.createRoleRequestIntent(context)
                                    if (roleIntent != null) {
                                        runCatching { roleLauncher.launch(roleIntent) }.onFailure {
                                            UltronAssistantRoleHelper.openDefaultAssistantSettings(context)
                                        }
                                    } else {
                                        UltronAssistantRoleHelper.openDefaultAssistantSettings(context)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wizard_set_default_assistant_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.primary)
                            ) {
                                Text("CHOOSE ULTRON IN SETTINGS", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { UltronAssistantRoleHelper.openDefaultAssistantSettings(context) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wizard_open_voice_settings_btn")
                            ) {
                                Text("OPEN PICKER")
                            }
                        }
                    }
                }

                1 -> {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        StepHeading(
                            stepLabel = "STEP 2 OF 6 • ESSENTIAL FOR VOICE",
                            title = "Microphone & \"Hey ULTRON\" Standby",
                            detail = "Grant microphone access for voice commands in English, Hindi, and Bengali, and optionally enable foreground standby listening."
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Microphone Permission",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary
                            )
                            StatusPill(
                                label = if (readiness.hasMicPermission) "GRANTED" else "NEEDED",
                                positive = readiness.hasMicPermission
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            enabled = !readiness.hasMicPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wizard_grant_mic_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.primary)
                        ) {
                            Text(if (readiness.hasMicPermission) "MICROPHONE READY" else "GRANT MICROPHONE")
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Foreground \"Hey ULTRON\" Standby", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                Text(
                                    "Runs with a persistent mic notification & instant mute toggle.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                            Switch(
                                checked = wakeRunning,
                                onCheckedChange = { enable ->
                                    if (enable && !readiness.hasMicPermission) {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.setWakeServiceEnabled(enable)
                                        refreshTick++
                                    }
                                },
                                modifier = Modifier.testTag("wizard_wake_switch"),
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Screen-Off Always-On Listening", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                Text(
                                    "Keeps 'Hey Ultron' active across apps & screen-off using a wake lock.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                            Switch(
                                checked = settings.wakeListeningMode == "ALWAYS",
                                onCheckedChange = { enable ->
                                    if (enable && !readiness.hasMicPermission) {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.setAlwaysOnWakeMode(enable)
                                        refreshTick++
                                    }
                                },
                                modifier = Modifier.testTag("wizard_always_wake_switch"),
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        HonestWarningCard(
                            title = "Battery Saver Note",
                            body = "Battery saver must be OFF for screen-off 'Hey Ultron' listening."
                        )
                    }
                }

                2 -> {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        StepHeading(
                            stepLabel = "STEP 3 OF 6 • OPTIONAL",
                            title = "Alerts & Notification Access",
                            detail = "Allows ULTRON to show assistant status notifications and, with your permission, read or summarize incoming notifications."
                        )
                        Spacer(Modifier.height(10.dp))
                        PermissionActionRow(
                            label = "System Notifications (Android 13+)",
                            detail = "Reminders, standby indicator, and media controls",
                            granted = readiness.hasPostNotifications,
                            actionLabel = "ALLOW",
                            tag = "wizard_post_notif_btn",
                            onAction = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        PermissionActionRow(
                            label = "Notification Reader Access",
                            detail = "Optional. OTP & sensitive bank codes stay blocked from being read aloud.",
                            granted = readiness.hasNotificationListener,
                            actionLabel = "OPEN SETTINGS",
                            tag = "wizard_notif_listener_btn",
                            onAction = { UltronAssistantRoleHelper.openNotificationListenerSettings(context) }
                        )
                    }
                }

                3 -> {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        StepHeading(
                            stepLabel = "STEP 4 OF 6 • OPTIONAL",
                            title = "Display Over Other Apps",
                            detail = "Needed only if you want ULTRON's draggable floating Arc Reactor avatar bubble over other apps. The Default Digital Assistant overlay itself works automatically without this permission."
                        )
                        Spacer(Modifier.height(10.dp))
                        PermissionActionRow(
                            label = "Overlay Permission",
                            detail = "Lets ULTRON float its quick-summon orb on top of apps",
                            granted = readiness.hasOverlayPermission,
                            actionLabel = "OPEN SETTINGS",
                            tag = "wizard_overlay_btn",
                            onAction = { UltronAssistantRoleHelper.openOverlaySettings(context) }
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Enable Floating Avatar Orb", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                Text("Show quick-access avatar outside ULTRON", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                            }
                            Switch(
                                checked = settings.floatingAvatarEnabled,
                                onCheckedChange = { enable ->
                                    if (enable && !readiness.hasOverlayPermission) {
                                        UltronAssistantRoleHelper.openOverlaySettings(context)
                                    } else {
                                        viewModel.updateSettings { it.copy(floatingAvatarEnabled = enable) }
                                        if (enable) UltronFloatingAvatarService.start(context)
                                        else UltronFloatingAvatarService.stop(context)
                                    }
                                },
                                modifier = Modifier.testTag("wizard_floating_avatar_switch"),
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary)
                            )
                        }
                    }
                }

                4 -> {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        StepHeading(
                            stepLabel = "STEP 5 OF 6 • OPTIONAL & STRICTLY OPT-IN",
                            title = "Screen Context & Accessibility",
                            detail = "By default, ULTRON does not read what is on your screen. Turn these on only if you want ULTRON to analyze active screen text or automate labeled UI controls when you ask."
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Share Screen Text on Assistant Invoke", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                    Text(
                                        "Uses official Android AssistStructure only when you summon ULTRON.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted
                                    )
                                }
                            }
                            Switch(
                                checked = settings.assistantAllowScreenContext,
                                onCheckedChange = { allowed ->
                                    viewModel.updateSettings { it.copy(assistantAllowScreenContext = allowed) }
                                },
                                modifier = Modifier.testTag("wizard_screen_context_switch"),
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        PermissionActionRow(
                            label = "Accessibility Service (UI Actions)",
                            detail = "Optional. Enables tap, scroll, and screen-reading commands only when explicitly authorized.",
                            granted = readiness.hasAccessibility,
                            actionLabel = "OPEN SETTINGS",
                            tag = "wizard_a11y_btn",
                            onAction = { UltronAssistantRoleHelper.openAccessibilitySettings(context) }
                        )
                    }
                }

                5 -> {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        StepHeading(
                            stepLabel = "STEP 6 OF 6 • RELIABILITY (${readiness.oemBrandLabel})",
                            title = "Battery Optimization & Background Reliability",
                            detail = "Aggressive battery killers on Android 15 and OEM skins like ${readiness.oemBrandLabel} can pause background standby or delay voice responses."
                        )
                        Spacer(Modifier.height(10.dp))
                        PermissionActionRow(
                            label = "Unrestricted Battery Mode",
                            detail = "Prevents the OS from killing ULTRON's assistant service",
                            granted = readiness.isIgnoringBatteryOptimizations,
                            actionLabel = "OPEN SETTINGS",
                            tag = "wizard_battery_btn",
                            onAction = { UltronAssistantRoleHelper.openBatteryOptimizationSettings(context) }
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { UltronAssistantRoleHelper.openAppDetailsSettings(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wizard_app_info_btn")
                        ) {
                            Text("OPEN APP INFO (AUTOSTART & BACKGROUND ACTIVITY)")
                        }
                        Spacer(Modifier.height(10.dp))
                        HonestWarningCard(
                            title = "${readiness.oemBrandLabel} Tip",
                            body = if (readiness.isManufacturerRestrictedOem) {
                                "On ${readiness.oemBrandLabel}: open App Info → Battery usage → enable 'Allow background activity' and 'Allow auto-launch'. You can also lock ULTRON in Recent Apps for instant response."
                            } else {
                                "Set ULTRON to 'Unrestricted' battery usage if you want standby listening and quick wake responsiveness after long idle periods."
                            }
                        )
                    }
                }
            }
        }

        // Bottom Navigation Controls
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.surfaceElevated.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (currentStep > 0) currentStep-- else onBack()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wizard_back_btn")
                ) {
                    Text(if (currentStep > 0) "PREVIOUS" else "SKIP")
                }

                Button(
                    onClick = {
                        if (currentStep < steps.lastIndex) {
                            currentStep++
                        } else {
                            viewModel.updateSettings { it.copy(assistantSetupCompleted = true) }
                            viewModel.showBanner("ULTRON Digital Assistant setup saved.")
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wizard_next_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.primary)
                ) {
                    Text(
                        if (currentStep < steps.lastIndex) "NEXT STEP" else "FINISH SETUP",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepHeading(stepLabel: String, title: String, detail: String) {
    val tokens = LocalUltronThemeTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stepLabel, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp), color = tokens.primary)
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
    }
}

@Composable
private fun BulletNote(text: String) {
    val tokens = LocalUltronThemeTokens.current
    Row(
        modifier = Modifier.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(tokens.primary)
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
    }
}

@Composable
private fun StatusPill(label: String, positive: Boolean) {
    val color = if (positive) JarvisEmerald else JarvisAmber
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PermissionActionRow(
    label: String,
    detail: String,
    granted: Boolean,
    actionLabel: String,
    tag: String,
    onAction: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tokens.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (granted) JarvisEmerald.copy(alpha = 0.55f) else tokens.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
            }
            if (granted) {
                StatusPill(label = "READY", positive = true)
            } else {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier.height(48.dp).testTag(tag)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    tag: String,
    onFix: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tokens.surface.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (granted) JarvisEmerald.copy(alpha = 0.5f) else tokens.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = if (granted) "$title granted" else "$title missing",
                    tint = if (granted) JarvisEmerald else tokens.textMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!granted) {
                OutlinedButton(
                    onClick = onFix,
                    modifier = Modifier.height(48.dp).testTag(tag)
                ) {
                    Text("ALLOW", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun HonestWarningCard(title: String, body: String) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = JarvisAmber.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, JarvisAmber.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = JarvisAmber)
            Text(body, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
    }
}
