package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronQuickToolsEngine
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.delay

@Composable
fun UltronQuickToolsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onInsertPromptToChat: (String) -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val groceryItems by viewModel.groceryItems.collectAsStateWithLifecycle()

    // Pomodoro state
    var pomoDurationMin by remember { mutableIntStateOf(25) }
    var pomoRemainingSec by remember { mutableIntStateOf(25 * 60) }
    var pomoRunning by remember { mutableStateOf(false) }
    var pomoCompleted by remember { mutableIntStateOf(0) }

    LaunchedEffect(pomoRunning) {
        while (pomoRunning && pomoRemainingSec > 0) {
            delay(1000L)
            pomoRemainingSec--
            if (pomoRemainingSec == 0) {
                pomoRunning = false
                pomoCompleted++
                Toast.makeText(context, "Focus session complete! Take a short break.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Breathing exercise state
    var breathingActive by remember { mutableStateOf(false) }
    var breathingElapsed by remember { mutableIntStateOf(0) }
    LaunchedEffect(breathingActive) {
        while (breathingActive) {
            delay(1000L)
            breathingElapsed++
        }
    }
    val (breathPhase, breathCount) = remember(breathingElapsed) {
        UltronQuickToolsEngine.breathingPhaseForSecond(breathingElapsed)
    }
    val orbScale by animateFloatAsState(
        targetValue = when {
            !breathingActive -> 0.85f
            breathPhase == "INHALE" -> 1.15f
            breathPhase == "EXHALE" -> 0.72f
            else -> 1.0f
        },
        animationSpec = tween(durationMillis = 800),
        label = "breath_orb"
    )

    // Password generator state
    var pwLength by remember { mutableIntStateOf(16) }
    var pwUpper by remember { mutableStateOf(true) }
    var pwDigits by remember { mutableStateOf(true) }
    var pwSymbols by remember { mutableStateOf(true) }
    var generatedPw by remember { mutableStateOf(UltronQuickToolsEngine.generatePassword(16, true, true, true)) }

    // Grocery input state
    var groceryDraft by remember { mutableStateOf("") }

    // Prompt library filter
    var selectedPromptCat by remember { mutableStateOf("All") }
    val promptCats = remember { listOf("All") + UltronQuickToolsEngine.PROMPT_LIBRARY.map { it.category }.distinct() }
    val filteredPrompts = remember(selectedPromptCat) {
        if (selectedPromptCat == "All") UltronQuickToolsEngine.PROMPT_LIBRARY
        else UltronQuickToolsEngine.PROMPT_LIBRARY.filter { it.category == selectedPromptCat }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("quick_tools_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
            }
            Column {
                Text(
                    "QUICK TOOLS HUB",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
                Text(
                    "Pomodoro · Breathing · Password · Grocery · 20 Prompts",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Focus Timer (Pomodoro)
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.primary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("FOCUS TIMER (POMODORO)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                        Text(
                            UltronQuickToolsEngine.formatTimerClock(pomoRemainingSec),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text("Completed today: $pomoCompleted", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 15, 5).forEach { m ->
                                OutlinedButton(onClick = {
                                    pomoRunning = false
                                    pomoDurationMin = m
                                    pomoRemainingSec = m * 60
                                }) { Text("${m}m") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { pomoRunning = !pomoRunning }, modifier = Modifier.testTag("pomo_toggle_btn")) {
                                Icon(if (pomoRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (pomoRunning) "Pause" else "Start")
                            }
                            OutlinedButton(onClick = {
                                pomoRunning = false
                                pomoRemainingSec = pomoDurationMin * 60
                            }) { Text("Reset") }
                        }
                    }
                }
            }

            // Box Breathing Exercise + Water Reminder toggle
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.secondary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("BREATHING (4-4-4-4) & HYDRATION", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.secondary)
                        Surface(
                            shape = CircleShape,
                            color = tokens.primary.copy(alpha = 0.18f),
                            border = BorderStroke(2.dp, tokens.primary),
                            modifier = Modifier.size(92.dp).scale(orbScale)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (breathingActive) breathPhase else "READY", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                                    if (breathingActive) {
                                        Text("$breathCount", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
                                    }
                                }
                            }
                        }
                        Button(onClick = {
                            breathingActive = !breathingActive
                            if (!breathingActive) breathingElapsed = 0
                        }) {
                            Text(if (breathingActive) "Stop Breathing" else "Start Breathing")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                                Text("Water reminder (every 2 hrs)", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                            }
                            Switch(
                                checked = settings.waterReminderEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSettings { it.copy(waterReminderEnabled = enabled) }
                                    viewModel.toggleWaterReminder(enabled)
                                }
                            )
                        }
                    }
                }
            }

            // Password Generator
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.success.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("PASSWORD GENERATOR", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.success)
                            Text(UltronQuickToolsEngine.passwordStrengthLabel(generatedPw), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.surfaceElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    generatedPw,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = tokens.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Password", generatedPw))
                                    Toast.makeText(context, "Password copied", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy password", tint = tokens.primary)
                                }
                            }
                        }
                        Text("Length: $pwLength", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                        Slider(
                            value = pwLength.toFloat(),
                            onValueChange = {
                                pwLength = it.toInt()
                                generatedPw = UltronQuickToolsEngine.generatePassword(pwLength, pwUpper, pwDigits, pwSymbols)
                            },
                            valueRange = 8f..40f
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            FilterToggle("A-Z", pwUpper) {
                                pwUpper = it
                                generatedPw = UltronQuickToolsEngine.generatePassword(pwLength, pwUpper, pwDigits, pwSymbols)
                            }
                            FilterToggle("0-9", pwDigits) {
                                pwDigits = it
                                generatedPw = UltronQuickToolsEngine.generatePassword(pwLength, pwUpper, pwDigits, pwSymbols)
                            }
                            FilterToggle("!@#", pwSymbols) {
                                pwSymbols = it
                                generatedPw = UltronQuickToolsEngine.generatePassword(pwLength, pwUpper, pwDigits, pwSymbols)
                            }
                        }
                        OutlinedButton(
                            onClick = { generatedPw = UltronQuickToolsEngine.generatePassword(pwLength, pwUpper, pwDigits, pwSymbols) },
                            modifier = Modifier.fillMaxWidth().testTag("pw_regen_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate New Password")
                        }
                    }
                }
            }

            // Grocery List (Room DB persisted)
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.warning.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("GROCERY LIST (${groceryItems.size})", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.warning)
                            Row {
                                IconButton(onClick = {
                                    val shareBody = groceryItems.joinToString("\n") {
                                        "${if (it.isChecked) "[x]" else "[ ]"} ${it.name}"
                                    }.ifBlank { "Grocery list is empty" }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Grocery List:\n$shareBody")
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Grocery List"))
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Share grocery list", tint = tokens.primary)
                                }
                                TextButton(onClick = { viewModel.clearCheckedGroceryItems() }) {
                                    Text("Clear Done")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = groceryDraft,
                                onValueChange = { groceryDraft = it },
                                singleLine = true,
                                placeholder = { Text("Add item (e.g. Milk 1L)") },
                                modifier = Modifier.weight(1f).testTag("grocery_input")
                            )
                            Button(
                                onClick = {
                                    if (groceryDraft.isNotBlank()) {
                                        viewModel.addGroceryItem(groceryDraft.trim())
                                        groceryDraft = ""
                                    }
                                },
                                modifier = Modifier.height(48.dp).testTag("grocery_add_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add item")
                            }
                        }
                        groceryItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isChecked,
                                    onCheckedChange = { checked ->
                                        viewModel.toggleGroceryItem(item.copy(isChecked = checked))
                                    }
                                )
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.isChecked) tokens.textSecondary else tokens.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteGroceryItem(item) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove item", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Unit Converter (Length, Weight, Temperature, Speed, Data)
            item {
                val categories = remember { com.example.engine.JarvisTools.unitCategories.keys.toList() }
                var selectedCat by remember { mutableStateOf(categories.first()) }
                val units = remember(selectedCat) { com.example.engine.JarvisTools.unitCategories[selectedCat].orEmpty() }
                var fromUnit by remember(selectedCat) { mutableStateOf(units.firstOrNull().orEmpty()) }
                var toUnit by remember(selectedCat) { mutableStateOf(units.getOrNull(1) ?: fromUnit) }
                var valueStr by remember { mutableStateOf("10") }
                val convertedText = remember(valueStr, fromUnit, toUnit, selectedCat) {
                    val v = valueStr.toDoubleOrNull()
                    if (v == null || fromUnit.isBlank() || toUnit.isBlank()) "—"
                    else {
                        val res = com.example.engine.JarvisTools.convertUnit(v, fromUnit, toUnit, selectedCat)
                        "${"%.3f".format(res).trimEnd('0').trimEnd('.')} $toUnit"
                    }
                }

                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("unit_converter_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("UNIT CONVERTER", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                val active = cat == selectedCat
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (active) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) tokens.primary else tokens.border),
                                    modifier = Modifier.height(48.dp).clickable { selectedCat = cat }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(cat, style = MaterialTheme.typography.labelSmall, color = if (active) tokens.primary else tokens.textSecondary)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = valueStr,
                                onValueChange = { valueStr = it },
                                singleLine = true,
                                label = { Text(fromUnit) },
                                modifier = Modifier.weight(1f)
                            )
                            Text("→", style = MaterialTheme.typography.titleLarge, color = tokens.primary)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.surfaceElevated,
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(convertedText, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.success)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val nextIdx = (units.indexOf(fromUnit) + 1) % units.size.coerceAtLeast(1)
                                fromUnit = units[nextIdx]
                            }, modifier = Modifier.weight(1f)) { Text("From: $fromUnit") }
                            OutlinedButton(onClick = {
                                val nextIdx = (units.indexOf(toUnit) + 1) % units.size.coerceAtLeast(1)
                                toUnit = units[nextIdx]
                            }, modifier = Modifier.weight(1f)) { Text("To: $toUnit") }
                        }
                    }
                }
            }

            // Text Expander / Quick Snippets (one-tap copy)
            item {
                val quickSnippets = remember {
                    listOf(
                        "On my way" to "Ami raste achi, 10-15 minute e pouche jabo.",
                        "Busy reply" to "Ekhon ektu busy achi Sir, free hoyei call korchi.",
                        "Meeting note" to "Thanks for the update! Let's review the action items shortly.",
                        "Email sign-off" to "Best regards,\nSent via Ultron"
                    )
                }
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                    color = tokens.surface,
                    border = BorderStroke(tokens.borderThickness, tokens.secondary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("QUICK TEXT SNIPPETS", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tokens.secondary)
                        quickSnippets.forEach { (title, snippetText) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.surfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText(title, snippetText))
                                        Toast.makeText(context, "Copied: $title", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                                        Text(snippetText, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy snippet", tint = tokens.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 20 Prompt Library templates
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "PROMPT LIBRARY (${filteredPrompts.size}/20)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = tokens.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        promptCats.forEach { cat ->
                            val selected = cat == selectedPromptCat
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) tokens.primary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                                border = BorderStroke(1.dp, if (selected) tokens.primary else tokens.border),
                                modifier = Modifier.height(48.dp).clickable { selectedPromptCat = cat }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                    Text(cat, style = MaterialTheme.typography.labelSmall, color = if (selected) tokens.primary else tokens.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            items(filteredPrompts, key = { it.id }) { tpl ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.surfaceElevated,
                    border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onInsertPromptToChat(tpl.prompt) }
                        .testTag("prompt_template_${tpl.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tpl.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                            Text(tpl.category, style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                        }
                        Text(tpl.prompt, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterToggle(label: String, active: Boolean, onToggle: (Boolean) -> Unit) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) tokens.success.copy(alpha = 0.22f) else tokens.surfaceElevated,
        border = BorderStroke(1.dp, if (active) tokens.success else tokens.border),
        modifier = Modifier.height(48.dp).clickable { onToggle(!active) }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (active) tokens.success else tokens.textSecondary)
        }
    }
}
