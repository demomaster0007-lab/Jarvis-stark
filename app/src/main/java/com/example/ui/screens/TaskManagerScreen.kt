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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronAgentRole
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TaskManagerScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val customCommands by viewModel.customCommands.collectAsStateWithLifecycle()
    val activeAgent by viewModel.activeAgent.collectAsStateWithLifecycle()
    val reasoningState by viewModel.reasoningState.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()

    var tabIndex by remember { mutableIntStateOf(0) } // 0=Planner & Logs, 1=Custom Commands, 2=Agents
    var planInput by remember { mutableStateOf("") }
    var scheduleMinutes by remember { mutableStateOf("15") }
    var showAddMacro by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp
        val compactHeight = maxHeight < 520.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Agents & Tasks",
                subtitle = "Multi-agent orchestration, task logs & custom voice macros",
                onBack = onBack,
                trailing = {
                    if (tabIndex == 1) {
                        IconButton(onClick = { showAddMacro = true }, modifier = Modifier.testTag("add_macro_btn")) {
                            Icon(Icons.Default.Add, contentDescription = "Add custom command", tint = JarvisCyan)
                        }
                    } else if (tabIndex == 0 && taskLogs.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearTaskLogs() }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear task logs", tint = JarvisIce)
                        }
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "TASKS (${taskLogs.size})",
                    "MACROS (${customCommands.size})",
                    "9 AGENTS"
                ).forEachIndexed { idx, label ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { tabIndex = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tabIndex == idx) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (tabIndex == idx) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (tabIndex == idx) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))

            when (tabIndex) {
                0 -> {
                    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                    @Composable
                    fun PlannerPane(modifier: Modifier = Modifier) {
                        Column(modifier = modifier) {
                            if (isThinking || isSpeaking || reasoningState.isActive || reasoningState.isPaused) {
                                HudGlassCard(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                                    borderColor = if (reasoningState.isPaused) JarvisAmber else JarvisCoral
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    if (reasoningState.isPaused) "TASK PAUSED • ${activeAgent.displayName}"
                                                    else "ACTIVE TASK • ${reasoningState.stage.label}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (reasoningState.isPaused) JarvisAmber else JarvisCoral
                                                )
                                                Text(
                                                    reasoningState.progressSummary.ifBlank { "Running via ${activeAgent.displayName}" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = JarvisTextSecondary
                                                )
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .clickable {
                                                        if (reasoningState.isPaused) viewModel.resumeActiveTask()
                                                        else viewModel.pauseActiveTask()
                                                    }
                                                    .testTag("task_pause_resume_btn"),
                                                shape = RoundedCornerShape(10.dp),
                                                color = JarvisAmber.copy(alpha = 0.18f),
                                                border = BorderStroke(1.dp, JarvisAmber)
                                            ) {
                                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                                    Text(if (reasoningState.isPaused) "RESUME" else "PAUSE", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .clickable { viewModel.cancelOngoingTask(spokenFeedback = false) }
                                                    .testTag("task_cancel_active_btn"),
                                                shape = RoundedCornerShape(10.dp),
                                                color = JarvisCoral.copy(alpha = 0.2f),
                                                border = BorderStroke(1.dp, JarvisCoral)
                                            ) {
                                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                                    Text("STOP", style = MaterialTheme.typography.labelSmall, color = JarvisCoral)
                                                }
                                            }
                                        }
                                        if (planInput.isNotBlank()) {
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .clickable {
                                                        viewModel.modifyPausedInstructionAndReplan(planInput)
                                                        planInput = ""
                                                    }
                                                    .testTag("task_replan_btn"),
                                                shape = RoundedCornerShape(8.dp),
                                                color = JarvisCyan.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, JarvisBorderBright)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("MODIFY & REPLAN WITH CURRENT INPUT", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                                Text("MULTI-STEP AUTONOMOUS PLANNER", style = MaterialTheme.typography.labelLarge, color = JarvisCyan)
                                Text(
                                    "Chain commands with ';', 'aur', 'ebong', or 'and then'. Run immediately or schedule later.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisTextSecondary
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "Morning Brief" to "daily briefing; weather check",
                                        "Focus Protocol" to "volume mute; open notes",
                                        "Night Protocol" to "turn off flashlight; volume mute"
                                    ).forEach { (presetLabel, presetCmd) ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = JarvisGlass,
                                            border = BorderStroke(1.dp, JarvisBorderSubtle),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clickable { planInput = presetCmd }
                                                .testTag("task_preset_${presetLabel.lowercase().replace(' ', '_')}")
                                        ) {
                                            Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                                Text(presetLabel, style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = planInput,
                                        onValueChange = { planInput = it },
                                        placeholder = { Text("Enter ordered workflow steps...", color = JarvisTextMuted) },
                                        modifier = Modifier.weight(1f).testTag("multi_step_plan_input"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = JarvisCyan,
                                            unfocusedBorderColor = JarvisBorderSubtle,
                                            focusedTextColor = JarvisArcWhite,
                                            unfocusedTextColor = JarvisTextPrimary
                                        )
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .height(52.dp)
                                            .clickable {
                                                if (planInput.isNotBlank()) {
                                                    viewModel.executePlanFromUi(planInput)
                                                    planInput = ""
                                                }
                                            }
                                            .testTag("run_plan_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = JarvisEmerald.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, JarvisEmerald)
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Execute plan", tint = JarvisEmerald, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("RUN", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = scheduleMinutes,
                                        onValueChange = { scheduleMinutes = it.filter { ch -> ch.isDigit() }.take(4) },
                                        singleLine = true,
                                        label = { Text("Delay (min)") },
                                        modifier = Modifier.width(105.dp)
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .clickable {
                                                val mins = scheduleMinutes.toLongOrNull() ?: 15L
                                                if (planInput.isNotBlank()) {
                                                    viewModel.scheduleFutureCommand(planInput, mins)
                                                    planInput = ""
                                                }
                                            }
                                            .testTag("schedule_plan_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = JarvisAmber.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, JarvisAmber)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("SCHEDULE FUTURE TASK", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    @Composable
                    fun LogsPane(modifier: Modifier = Modifier) {
                        if (taskLogs.isEmpty()) {
                            HudGlassCard(modifier = modifier.padding(4.dp)) {
                                Text("No autonomous task executions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
                            }
                        } else {
                            LazyColumn(
                                modifier = modifier,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                items(taskLogs, key = { it.id }) { task ->
                                    val statusColor = when (task.status) {
                                        "SUCCESS" -> JarvisEmerald
                                        "FAILED" -> JarvisCoral
                                        "RUNNING" -> JarvisAmber
                                        else -> JarvisCyan
                                    }
                                    HudGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = statusColor.copy(alpha = 0.45f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "#${task.planId} STEP ${task.stepOrder} • ${task.agentName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = JarvisCyan,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            StatusPill(label = task.status, color = statusColor)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(task.title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "${fmt.format(Date(task.timestamp))} • ${task.resultMessage}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = JarvisTextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (task.status == "FAILED") {
                                                IconButton(onClick = { viewModel.retryTaskStep(task) }) {
                                                    Icon(Icons.Default.Refresh, contentDescription = "Retry failed step", tint = JarvisAmber)
                                                }
                                            }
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
                            PlannerPane(
                                modifier = Modifier
                                    .weight(0.45f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                            )
                            LogsPane(modifier = Modifier.weight(0.55f).fillMaxHeight())
                        }
                    } else {
                        PlannerPane(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        LogsPane(modifier = Modifier.weight(1f).fillMaxWidth())
                    }
                }
                1 -> {
                    if (customCommands.isEmpty()) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                            Text(
                                "Create custom voice trigger phrases (e.g. \"Night protocol\" -> \"turn off flashlight; volume mute\") that run automatically when spoken or typed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisTextSecondary
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            gridItems(customCommands, key = { it.id }) { cmd ->
                                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("\"${cmd.triggerPhrase}\" • ${cmd.agentRole}", style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                            Text(cmd.actionSteps, style = MaterialTheme.typography.bodySmall, color = JarvisEmerald)
                                        }
                                        Switch(
                                            checked = cmd.isEnabled,
                                            onCheckedChange = { viewModel.toggleCustomCommand(cmd) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                                        )
                                        IconButton(onClick = { viewModel.deleteCustomCommand(cmd) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete macro", tint = JarvisCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (wideLandscape) 2 else 1),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        gridItems(UltronAgentRole.entries, key = { it.code }) { role ->
                            val isActive = role == activeAgent
                            HudGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (isActive) JarvisEmerald else JarvisBorderSubtle
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(role.displayName.uppercase(), style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                    StatusPill(label = if (isActive) "LAST ACTIVE" else role.code, color = if (isActive) JarvisEmerald else JarvisCyan)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(role.specialtyPrompt, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMacro) {
        var phrase by remember { mutableStateOf("") }
        var steps by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(UltronAgentRole.AUTOMATION.code) }

        AlertDialog(
            onDismissRequest = { showAddMacro = false },
            title = { Text("New Custom Voice Command") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = phrase, onValueChange = { phrase = it }, label = { Text("Trigger Phrase (e.g. Work mode)") }, singleLine = true)
                    OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps (semicolon separated)") })
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("AUTOMATION", "PRODUCTIVITY", "CODING", "MAIN").forEach { r ->
                            Surface(
                                modifier = Modifier.height(48.dp).clickable { selectedRole = r },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectedRole == r) JarvisCyan.copy(alpha = 0.25f) else JarvisGlass,
                                border = BorderStroke(1.dp, if (selectedRole == r) JarvisBorderBright else JarvisBorderSubtle)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(r, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addCustomCommand(phrase, selectedRole, steps)
                    showAddMacro = false
                }) { Text("SAVE", color = JarvisCyan) }
            },
            dismissButton = { TextButton(onClick = { showAddMacro = false }) { Text("CANCEL") } }
        )
    }
}
