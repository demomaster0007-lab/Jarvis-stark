package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel

@Composable
fun SmartHomeScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val devices by viewModel.smartHomeDevices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showAddDevice by remember { mutableStateOf(false) }
    var showHubConfig by remember { mutableStateOf(false) }

    val hubConnected = settings.homeAssistantUrl.isNotBlank() && settings.homeAssistantToken.isNotBlank()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Smart Home",
                subtitle = "Extensible IoT & Home Assistant bridge",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { showAddDevice = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add smart device", tint = JarvisCyan)
                    }
                }
            )

            @Composable
            fun HubCard(modifier: Modifier = Modifier) {
                HudGlassCard(
                    modifier = modifier,
                    borderColor = if (hubConnected) JarvisEmerald.copy(alpha = 0.5f) else JarvisAmber.copy(alpha = 0.5f)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("HOME ASSISTANT HUB", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                        StatusPill(label = if (hubConnected) "CONFIGURED" else "LOCAL REGISTRY", color = if (hubConnected) JarvisEmerald else JarvisAmber)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (hubConnected) "Commands dispatch directly to ${settings.homeAssistantUrl}/api/services."
                        else "No Home Assistant URL/token set. Devices operate in local registry mode until you connect a real hub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(48.dp).clickable { showHubConfig = true },
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, JarvisBorderBright)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(if (hubConnected) "EDIT HUB CREDENTIALS" else "CONNECT HOME ASSISTANT", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                        }
                    }
                }
            }

            @Composable
            fun DevicesList(modifier: Modifier = Modifier) {
                if (devices.isEmpty()) {
                    HudGlassCard(modifier = modifier.padding(4.dp)) {
                        Text("No smart devices registered yet. Tap + to add lights, plugs, fans, TVs, cameras, or appliances with optional Home Assistant entity IDs.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                    }
                } else {
                    LazyColumn(
                        modifier = modifier,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        items(devices, key = { it.id }) { dev ->
                            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${dev.category.uppercase()} • ${dev.room.uppercase()}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                        Text(dev.name, style = MaterialTheme.typography.titleLarge, color = JarvisArcWhite)
                                        if (dev.entityId.isNotBlank()) {
                                            Text(dev.entityId, style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                        }
                                    }
                                    Switch(
                                        checked = dev.isOn,
                                        onCheckedChange = { viewModel.toggleSmartDevice(dev) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                                    )
                                    IconButton(onClick = { viewModel.deleteSmartDevice(dev) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete device", tint = JarvisCoral)
                                    }
                                }
                                if (dev.category == "Light" || dev.category == "Fan") {
                                    Slider(
                                        value = dev.brightness.toFloat(),
                                        onValueChange = { viewModel.updateSmartDeviceBrightness(dev, it.toInt()) },
                                        valueRange = 0f..100f,
                                        colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubCard(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    )
                    DevicesList(modifier = Modifier.weight(0.58f).fillMaxHeight())
                }
            } else {
                HubCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
                Spacer(Modifier.height(10.dp))
                DevicesList(modifier = Modifier.weight(1f).fillMaxWidth())
            }
        }
    }

    if (showAddDevice) {
        var name by remember { mutableStateOf("") }
        var room by remember { mutableStateOf("Studio") }
        var category by remember { mutableStateOf("Light") }
        var entityId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDevice = false },
            title = { Text("Register Smart Device") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name") }, singleLine = true)
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Type (Light/Plug/Fan/TV/Camera)") }, singleLine = true)
                    OutlinedTextField(value = entityId, onValueChange = { entityId = it }, label = { Text("HA Entity ID (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addSmartDevice(name, room, category, entityId)
                    showAddDevice = false
                }) { Text("ADD", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showAddDevice = false }) { Text("CANCEL") } }
        )
    }

    if (showHubConfig) {
        var url by remember { mutableStateOf(settings.homeAssistantUrl) }
        var token by remember { mutableStateOf(settings.homeAssistantToken) }
        AlertDialog(
            onDismissRequest = { showHubConfig = false },
            title = { Text("Home Assistant API") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Base URL (https://...)") }, singleLine = true)
                    OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Long-Lived Access Token") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateSettings { it.copy(homeAssistantUrl = url.trim(), homeAssistantToken = token.trim()) }
                    showHubConfig = false
                    viewModel.showBanner("Home Assistant configuration saved locally.")
                }) { Text("SAVE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showHubConfig = false }) { Text("CANCEL") } }
        )
    }
}
