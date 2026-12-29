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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel

@Composable
fun AutomationScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenTaskManager: () -> Unit = {}
) {
    val rules by viewModel.automations.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Automations",
                subtitle = "WorkManager briefings, scheduled & multi-step workflows",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { showCreate = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Create automation", tint = JarvisCyan)
                    }
                }
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .height(48.dp)
                    .clickable { onOpenTaskManager() },
                shape = RoundedCornerShape(10.dp),
                color = JarvisCyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, JarvisBorderBright)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("OPEN MULTI-STEP PLANNER & 9 AI AGENTS", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                gridItems(rules, key = { it.id }) { rule ->
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rule.triggerType}  →  ${rule.actionType}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                Text(rule.name, style = MaterialTheme.typography.titleLarge, color = JarvisArcWhite)
                                if (rule.parameter.isNotBlank()) {
                                    Text(rule.parameter, style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                                }
                                if (rule.triggerType == "DAILY_BRIEFING") {
                                    Text("Scheduled time: ${rule.scheduledTime} (24h WorkManager)", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                }
                            }
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { viewModel.toggleAutomation(rule) },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.weight(1f).height(48.dp).clickable { viewModel.runAutomationNow(rule) },
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.PlayArrow, null, tint = JarvisArcWhite)
                                    Text("RUN NOW", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteAutomation(rule) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete automation", tint = JarvisCoral)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf("CHARGING_START") }
        var action by remember { mutableStateOf("ANNOUNCE") }
        var param by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("08:00") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Automation Rule") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule Name") }, singleLine = true)
                    OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Trigger (CHARGING_START / DAILY_BRIEFING / BLUETOOTH_CONNECT)") }, singleLine = true)
                    OutlinedTextField(value = action, onValueChange = { action = it }, label = { Text("Action (ANNOUNCE / BRIEFING / OPEN_APP / FLASHLIGHT)") }, singleLine = true)
                    OutlinedTextField(value = param, onValueChange = { param = it }, label = { Text("Message or App Name") }, singleLine = true)
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Schedule HH:mm (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addAutomation(name, trigger.uppercase(), action.uppercase(), param, time)
                    showCreate = false
                }) { Text("CREATE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("CANCEL") } }
        )
    }
}
