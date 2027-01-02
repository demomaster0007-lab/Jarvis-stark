package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CONDITION_OPTIONS = listOf(
    "ANY" to "Any State",
    "CHARGING" to "Charging",
    "BATTERY_ABOVE_30" to "Battery >30%",
    "BATTERY_LOW" to "Battery <=20%",
    "WIFI_CONNECTED" to "Wi-Fi On"
)

@Composable
fun AutomationScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenTaskManager: () -> Unit = {}
) {
    val rules by viewModel.automations.collectAsStateWithLifecycle()
    val logs by viewModel.automationLogs.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Rules, 1=Execution Logs
    val tokens = LocalUltronThemeTokens.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Automations",
                subtitle = "Conditional triggers, delayed steps & WorkManager workflows",
                onBack = onBack,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeTab == 1 && logs.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.clearAutomationLogs() },
                                modifier = Modifier.testTag("clear_automation_logs_btn")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear automation logs", tint = tokens.warning)
                            }
                        }
                        IconButton(
                            onClick = { showCreate = true },
                            modifier = Modifier.testTag("create_automation_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create automation", tint = tokens.primary)
                        }
                    }
                }
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .height(48.dp)
                    .clickable { onOpenTaskManager() }
                    .testTag("open_planner_from_automation_btn"),
                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                color = tokens.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, tokens.borderStrong)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("OPEN MULTI-STEP PLANNER & 9 AI AGENTS", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                }
            }

            // Tab switcher: Rules vs Logs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "RULES (${rules.size})", 1 to "EXECUTION LOGS (${logs.size})").forEach { (idx, label) ->
                    val selected = activeTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { activeTab = idx }
                            .testTag("automation_tab_$idx"),
                        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                        color = if (selected) tokens.primary.copy(alpha = 0.2f) else tokens.surface,
                        border = BorderStroke(1.dp, if (selected) tokens.primary else tokens.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) tokens.textPrimary else tokens.textSecondary)
                        }
                    }
                }
            }

            // Quick Rule Templates strip
            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                viewModel.addAutomation(
                                    name = "Morning Wi-Fi Briefing",
                                    triggerType = "DAILY_BRIEFING",
                                    actionType = "BRIEFING",
                                    parameter = "Run weather and pending tasks briefing",
                                    scheduledTime = "08:00",
                                    conditionType = "WIFI_CONNECTED",
                                    delaySeconds = 0
                                )
                            }
                            .testTag("template_morning_briefing_btn"),
                        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                        color = tokens.success.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.5f))
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("+ Morning Briefing (Wi-Fi)", style = MaterialTheme.typography.labelSmall, color = tokens.success)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                viewModel.addAutomation(
                                    name = "Desk Dock Multi-Routine",
                                    triggerType = "CHARGING_START",
                                    actionType = "MULTI",
                                    parameter = "turn off flashlight; show status briefing",
                                    scheduledTime = "09:00",
                                    conditionType = "CHARGING",
                                    delaySeconds = 3
                                )
                            }
                            .testTag("template_desk_routine_btn"),
                        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                        color = tokens.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.borderStrong)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("+ Desk Dock Multi-Step", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                        }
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
                                    Text("${rule.triggerType} -> ${rule.actionType}", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                                    Text(rule.name, style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                                    if (rule.parameter.isNotBlank()) {
                                        Text(rule.parameter, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = "COND: ${rule.conditionType}",
                                            color = if (rule.conditionType == "ANY") tokens.primary else tokens.warning
                                        )
                                        if (rule.delaySeconds > 0) {
                                            StatusPill(label = "DELAY ${rule.delaySeconds}s", color = tokens.success)
                                        }
                                    }
                                    if (rule.triggerType == "DAILY_BRIEFING") {
                                        Text(
                                            "Scheduled: ${rule.scheduledTime} (WorkManager)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textMuted,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                                Switch(
                                    checked = rule.isEnabled,
                                    onCheckedChange = { viewModel.toggleAutomation(rule) },
                                    modifier = Modifier.testTag("toggle_rule_${rule.id}"),
                                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = tokens.success)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.runAutomationNow(rule) }
                                        .testTag("run_rule_${rule.id}"),
                                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(12.dp)),
                                    color = tokens.primary.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, tokens.borderStrong)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Default.PlayArrow, null, tint = tokens.textPrimary)
                                        Text("RUN NOW", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.deleteAutomation(rule) },
                                    modifier = Modifier.testTag("delete_rule_${rule.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete automation", tint = tokens.error)
                                }
                            }
                        }
                    }
                }
            } else {
                if (logs.isEmpty()) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                        Text(
                            "No automation execution logs recorded yet. Run any rule or trigger condition checks to view EXECUTED vs SKIPPED_CONDITION audit entries.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                } else {
                    val fmt = remember { SimpleDateFormat("MMM d HH:mm:ss", Locale.getDefault()) }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        items(logs, key = { it.id }) { log ->
                            val pillColor = when (log.status) {
                                "EXECUTED" -> tokens.success
                                "SKIPPED_CONDITION" -> tokens.warning
                                else -> tokens.error
                            }
                            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(log.ruleName, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary, modifier = Modifier.weight(1f))
                                    StatusPill(label = log.status, color = pillColor)
                                }
                                if (log.details.isNotBlank()) {
                                    Text(log.details, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary, modifier = Modifier.padding(top = 4.dp))
                                }
                                Text(fmt.format(Date(log.timestamp)), style = MaterialTheme.typography.labelSmall, color = tokens.textMuted, modifier = Modifier.padding(top = 4.dp))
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
        var action by remember { mutableStateOf("MULTI") }
        var param by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("08:00") }
        var conditionType by remember { mutableStateOf("ANY") }
        var delayText by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Conditional Automation") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Rule Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_rule_name_input")
                    )
                    OutlinedTextField(
                        value = trigger,
                        onValueChange = { trigger = it },
                        label = { Text("Trigger (CHARGING_START / DAILY_BRIEFING / BLUETOOTH_CONNECT)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = action,
                        onValueChange = { action = it },
                        label = { Text("Action (MULTI / ANNOUNCE / BRIEFING / OPEN_APP / FLASHLIGHT)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = param,
                        onValueChange = { param = it },
                        label = { Text("Parameter (separate MULTI steps with ';')") },
                        modifier = Modifier.fillMaxWidth().testTag("new_rule_param_input")
                    )
                    Text("Condition Gate", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CONDITION_OPTIONS.forEach { (code, lbl) ->
                            val active = conditionType == code
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { conditionType = code }
                                    .testTag("cond_chip_$code"),
                                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(12.dp)),
                                color = if (active) tokens.primary.copy(alpha = 0.22f) else tokens.surface,
                                border = BorderStroke(1.dp, if (active) tokens.primary else tokens.border)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) tokens.textPrimary else tokens.textSecondary)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = delayText,
                            onValueChange = { delayText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Delay (sec)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = time,
                            onValueChange = { time = it },
                            label = { Text("HH:mm (Daily)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addAutomation(
                            name = name,
                            triggerType = trigger.uppercase(),
                            actionType = action.uppercase(),
                            parameter = param,
                            scheduledTime = time,
                            conditionType = conditionType,
                            delaySeconds = delayText.toIntOrNull() ?: 0
                        )
                        showCreate = false
                    },
                    modifier = Modifier.testTag("confirm_create_rule_btn")
                ) { Text("CREATE", color = tokens.primary) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("CANCEL") } }
        )
    }
}
