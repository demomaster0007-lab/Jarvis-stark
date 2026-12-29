package com.example.ui.screens

import android.Manifest
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import com.example.ui.components.MetricRow
import com.example.ui.components.SectionHeaderText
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
fun DeviceControlScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    var phoneTarget by remember { mutableStateOf("") }
    var smsBody by remember { mutableStateOf("") }
    var showConfirmCall by remember { mutableStateOf(false) }
    var showConfirmSms by remember { mutableStateOf(false) }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshTelemetry() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudSubScreenHeader("Device Control", "Native Android hardware & system actions", onBack)

            // Hardware toggles
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp)
                        .clickable { viewModel.deviceController.toggleFlashlight() }
                        .testTag("control_torch_btn"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (t.flashlightOn) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (t.flashlightOn) JarvisCyan else JarvisBorderSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            if (t.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Flashlight",
                            tint = if (t.flashlightOn) JarvisArcWhite else JarvisIce
                        )
                        Text(
                            if (t.flashlightOn) "TORCH ON" else "TORCH OFF",
                            style = MaterialTheme.typography.labelMedium,
                            color = JarvisArcWhite
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp)
                        .clickable {
                            viewModel.deviceController.vibratePulse(180L)
                            viewModel.showBanner("Haptic test pulse executed.")
                        }
                        .testTag("control_vibrate_btn"),
                    shape = RoundedCornerShape(12.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Vibration, contentDescription = "Vibrate", tint = JarvisEmerald)
                        Text("HAPTIC PULSE", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp)
                        .clickable {
                            if (!t.hasLocationPermission) locPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            else viewModel.refreshTelemetry()
                        }
                        .testTag("control_location_btn"),
                    shape = RoundedCornerShape(12.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, if (t.hasLocationPermission) JarvisEmerald.copy(alpha = 0.5f) else JarvisBorderSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = "Location", tint = if (t.hasLocationPermission) JarvisEmerald else JarvisCyan)
                        Text("LOCATION", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                    }
                }
            }

            @Composable
            fun AudioDisplaySection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Audio & Display", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("MEDIA VOLUME  •  ${t.mediaVolume}/${t.mediaVolumeMax}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = t.mediaVolume.toFloat(),
                            onValueChange = { viewModel.deviceController.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt()) },
                            valueRange = 0f..t.mediaVolumeMax.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                        )

                        Text("RING VOLUME  •  ${t.ringVolume}/${t.ringVolumeMax}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = t.ringVolume.toFloat(),
                            onValueChange = { viewModel.deviceController.setStreamVolume(AudioManager.STREAM_RING, it.toInt()) },
                            valueRange = 0f..t.ringVolumeMax.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(thumbColor = JarvisIce, activeTrackColor = JarvisIce)
                        )

                        Text("ALARM VOLUME  •  ${t.alarmVolume}/${t.alarmVolumeMax}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = t.alarmVolume.toFloat(),
                            onValueChange = { viewModel.deviceController.setStreamVolume(AudioManager.STREAM_ALARM, it.toInt()) },
                            valueRange = 0f..t.alarmVolumeMax.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(thumbColor = JarvisEmerald, activeTrackColor = JarvisEmerald)
                        )

                        Spacer(Modifier.height(4.dp))
                        Text("SCREEN BRIGHTNESS  •  ${t.screenBrightness}/255", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        if (t.canWriteSettings) {
                            Slider(
                                value = t.screenBrightness.toFloat(),
                                onValueChange = { viewModel.deviceController.setScreenBrightness(it.toInt()) },
                                valueRange = 10f..255f,
                                colors = SliderDefaults.colors(thumbColor = JarvisArcWhite, activeTrackColor = JarvisCyan)
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable { viewModel.appLauncher.openSystemSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS) },
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("AUTHORIZE BRIGHTNESS CONTROL", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun CommsAndShortcutsSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeaderText("Phone & SMS Drafts", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text(
                            "Respects Android default dialer & SMS handlers. Actions always require confirmation before opening.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = phoneTarget,
                            onValueChange = { phoneTarget = it },
                            label = { Text("Phone Number", color = JarvisTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisCyan,
                                unfocusedBorderColor = JarvisBorderSubtle,
                                focusedTextColor = JarvisArcWhite,
                                unfocusedTextColor = JarvisTextPrimary
                            )
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = smsBody,
                            onValueChange = { smsBody = it },
                            label = { Text("SMS Message Draft", color = JarvisTextSecondary) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisCyan,
                                unfocusedBorderColor = JarvisBorderSubtle,
                                focusedTextColor = JarvisArcWhite,
                                unfocusedTextColor = JarvisTextPrimary
                            )
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { showConfirmCall = true }
                                    .testTag("open_dialer_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisEmerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.6f))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Call, null, tint = JarvisEmerald)
                                    Spacer(Modifier.padding(3.dp))
                                    Text("DIALER", style = MaterialTheme.typography.labelLarge, color = JarvisEmerald)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { showConfirmSms = true }
                                    .testTag("prepare_sms_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Sms, null, tint = JarvisArcWhite)
                                    Spacer(Modifier.padding(3.dp))
                                    Text("SMS DRAFT", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                                }
                            }
                        }
                    }

                    SectionHeaderText("Quick System Shortcuts", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        MetricRow("Location Coordinates", t.locationSummary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickSettingBtn("WI-FI", Modifier.weight(1f)) { viewModel.appLauncher.openSystemSettings(Settings.ACTION_WIFI_SETTINGS) }
                            QuickSettingBtn("BLUETOOTH", Modifier.weight(1f)) { viewModel.appLauncher.openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
                            QuickSettingBtn("DISPLAY", Modifier.weight(1f)) { viewModel.appLauncher.openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS) }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AudioDisplaySection(Modifier.weight(1f))
                    CommsAndShortcutsSection(Modifier.weight(1f))
                }
            } else {
                AudioDisplaySection(Modifier.fillMaxWidth())
                CommsAndShortcutsSection(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showConfirmCall) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showConfirmCall = false },
            title = { Text("Open Dialer?") },
            text = { Text("Prepare a call to ${phoneTarget.ifBlank { "blank dialer" }}?") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showConfirmCall = false
                    viewModel.appLauncher.openDialer(phoneTarget)
                }) { Text("OPEN", color = JarvisCyan) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showConfirmCall = false }) { Text("CANCEL") }
            }
        )
    }

    if (showConfirmSms) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showConfirmSms = false },
            title = { Text("Prepare SMS Draft?") },
            text = { Text("Open your default SMS app with a draft to ${phoneTarget.ifBlank { "selected contact" }}?") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showConfirmSms = false
                    viewModel.appLauncher.openSmsDraft(phoneTarget, smsBody)
                }) { Text("OPEN DRAFT", color = JarvisCyan) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showConfirmSms = false }) { Text("CANCEL") }
            }
        )
    }
}

@Composable
private fun QuickSettingBtn(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(48.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = JarvisGlass,
        border = BorderStroke(1.dp, JarvisBorderSubtle)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisIce)
        }
    }
}
