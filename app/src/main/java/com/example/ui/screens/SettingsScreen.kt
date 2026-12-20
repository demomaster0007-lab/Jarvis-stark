package com.example.ui.screens

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.SectionHeaderText
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel

@Composable
fun SettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    var wakePhrase by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase) }
    var addressTitle by remember(settings.preferredAddressTitle) { mutableStateOf(settings.preferredAddressTitle) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HudSubScreenHeader("AI Settings", "Neural core, voice profile, wake standby & HUD", onBack)

        SectionHeaderText("Gemini AI Engine", Modifier.padding(horizontal = 4.dp))
        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text("STATUS: $geminiStatus", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
            Spacer(Modifier.height(8.dp))
            Text("PRIMARY MODEL", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "gemini-4-hydrogen" to "HYDROGEN",
                    "gemini-3.5-flash-lite" to "FLASH LITE",
                    "gemini-3.8-flash" to "FLASH 3.8"
                ).forEach { (modelId, label) ->
                    val active = settings.preferredModel == modelId
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable { viewModel.updateSettings { it.copy(preferredModel = modelId) } },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable { viewModel.testGeminiConnection() }
                    .testTag("settings_test_ai_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisCyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, JarvisBorderBright)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("VERIFY FIREBASE AI LOGIC LINK", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                }
            }
        }

        SectionHeaderText("Personality & Voice", Modifier.padding(horizontal = 4.dp))
        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = addressTitle,
                    onValueChange = { addressTitle = it },
                    label = { Text("Address You As") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier.height(48.dp).clickable {
                        viewModel.updateSettings { it.copy(preferredAddressTitle = addressTitle.ifBlank { "sir" }) }
                        viewModel.showBanner("Greeting title saved.")
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text("SAVE", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-Speak AI Responses", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                Switch(
                    checked = settings.autoSpeakReplies,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSpeakReplies = v) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                )
            }

            Text("VOICE PITCH (Calm Male Default) • ${"%.2f".format(settings.speechPitch)}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Slider(
                value = settings.speechPitch,
                onValueChange = { v -> viewModel.updateSettings { it.copy(speechPitch = v) } },
                valueRange = 0.65f..1.25f,
                colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
            )

            Text("SPEAKING RATE • ${"%.2f".format(settings.speechSpeed)}x", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Slider(
                value = settings.speechSpeed,
                onValueChange = { v -> viewModel.updateSettings { it.copy(speechSpeed = v) } },
                valueRange = 0.65f..1.5f,
                colors = SliderDefaults.colors(thumbColor = JarvisIce, activeTrackColor = JarvisIce)
            )

            if (voices.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("INSTALLED VOICES (${voices.size})", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                Spacer(Modifier.height(6.dp))
                voices.take(6).forEach { v ->
                    val active = settings.selectedVoiceName == v.name
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable {
                                viewModel.updateSettings { it.copy(selectedVoiceName = v.name, voiceLanguage = v.localeTag) }
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) JarvisEmerald.copy(alpha = 0.16f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisEmerald else JarvisBorderSubtle)
                    ) {
                        Text(
                            v.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (active) JarvisEmerald else JarvisTextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        SectionHeaderText("Wake-Word Standby Service", Modifier.padding(horizontal = 4.dp))
        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), borderColor = JarvisAmber.copy(alpha = 0.5f)) {
            Text(
                "Android 15 restricts silent background hotword listening to system apps. Enabling standby runs a visible Foreground Microphone Service with a persistent notification and instant Pause button.",
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisTextSecondary
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = wakePhrase,
                onValueChange = { wakePhrase = it },
                label = { Text("Wake Phrase") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Foreground Standby Mode", style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                    Text(if (wakeRunning) "Service active" else "Service paused", style = MaterialTheme.typography.labelSmall, color = if (wakeRunning) JarvisEmerald else JarvisTextMuted)
                }
                Switch(
                    checked = wakeRunning,
                    onCheckedChange = { enabled ->
                        viewModel.updateSettings { it.copy(wakeWordPhrase = wakePhrase.ifBlank { "Hey JARVIS" }) }
                        viewModel.setWakeServiceEnabled(enabled)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisAmber)
                )
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                    viewModel.appLauncher.openSystemSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                },
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderSubtle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("BATTERY OPTIMIZATION SETTINGS", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                }
            }
        }

        SectionHeaderText("Holographic Visuals", Modifier.padding(horizontal = 4.dp))
        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("FULL", "BALANCED", "MINIMAL").forEach { mode ->
                    val active = settings.visualEffects == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { viewModel.updateSettings { it.copy(visualEffects = mode) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(mode, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
