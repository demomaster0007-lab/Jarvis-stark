package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DesktopWidgetEntity
import com.example.data.local.NoteEntity
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.engine.DesktopWidgetType
import com.example.engine.DeviceTelemetry
import com.example.engine.WeatherReport
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DesktopWidgetCard(
    widget: DesktopWidgetEntity,
    telemetry: DeviceTelemetry,
    weatherReport: WeatherReport?,
    pendingNotes: List<NoteEntity>,
    reactorConfig: ArcReactorConfig,
    editMode: Boolean,
    onRemove: () -> Unit,
    onToggleSize: () -> Unit,
    onQuickAiPrompt: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenReactor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val kind = remember(widget.widgetType) { DesktopWidgetType.fromId(widget.widgetType) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var aiPrompt by remember { mutableStateOf("") }

    LaunchedEffect(kind) {
        if (kind == DesktopWidgetType.CLOCK || kind == DesktopWidgetType.CALENDAR) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    Surface(
        modifier = modifier
            .testTag("desktop_widget_${widget.widgetType}"),
        shape = RoundedCornerShape(tokens.cornerRadius),
        color = tokens.surface.copy(alpha = (widget.opacity * tokens.surfaceOpacity).coerceIn(0.45f, 0.98f)),
        border = BorderStroke(
            width = if (editMode) 1.4.dp else tokens.borderThickness,
            color = if (editMode) tokens.primary else tokens.border
        ),
        shadowElevation = tokens.shadowElevation
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    widget.title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = tokens.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (editMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onToggleSize) {
                            Text("${widget.colSpan}x${widget.rowSpan}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Default.Close, contentDescription = "Remove widget", tint = UltronCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            when (kind) {
                DesktopWidgetType.CLOCK -> {
                    val timeStr = remember(nowMillis) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis)) }
                    val dayStr = remember(nowMillis) { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(nowMillis)) }
                    Text(timeStr, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
                    Text(dayStr, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
                DesktopWidgetType.CALENDAR -> {
                    val openCount = pendingNotes.count { !it.isCompleted }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                        Text("$openCount Pending Task(s)", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                    }
                    pendingNotes.filter { !it.isCompleted }.take(2).forEach { n ->
                        Text("• ${n.title}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (openCount == 0) {
                        Text("Schedule clear", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                    }
                }
                DesktopWidgetType.WEATHER -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onRefreshWeather),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Cloud, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    weatherReport?.let { "%.0f°C • %s".format(it.temperatureC, it.condition) } ?: "Tap to Load Weather",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    weatherReport?.locationName ?: "GPS / IP Fallback",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                    }
                }
                DesktopWidgetType.BATTERY -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                            contentDescription = "Battery",
                            tint = if (telemetry.isCharging) JarvisEmerald else tokens.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            "${if (telemetry.batteryPercent >= 0) telemetry.batteryPercent else 0}%",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                    }
                    Text("${telemetry.chargingSource} • ${telemetry.batteryTempC.toInt()}°C", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                }
                DesktopWidgetType.STORAGE -> {
                    val used = (telemetry.storageTotalGb - telemetry.storageAvailableGb).coerceAtLeast(0.0)
                    val pct = if (telemetry.storageTotalGb > 0.0) (used / telemetry.storageTotalGb).toFloat().coerceIn(0f, 1f) else 0f
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenStorage),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(18.dp))
                        Text("%.1f / %.1f GB Free".format(telemetry.storageAvailableGb, telemetry.storageTotalGb), style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                    }
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = tokens.primary,
                        trackColor = tokens.surfaceElevated
                    )
                }
                DesktopWidgetType.TELEMETRY -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = JarvisEmerald, modifier = Modifier.size(18.dp))
                        Text("RAM Free: %.2f / %.2f GB".format(telemetry.ramAvailableGb, telemetry.ramTotalGb), style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                    }
                    Text("Network: ${telemetry.networkType} • Battery ${telemetry.batteryPercent}%", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                }
                DesktopWidgetType.QUICK_AI -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = aiPrompt,
                            onValueChange = { aiPrompt = it },
                            placeholder = { Text("Ask ULTRON...", color = tokens.textMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.primary,
                                unfocusedBorderColor = tokens.border,
                                focusedTextColor = tokens.textPrimary,
                                unfocusedTextColor = tokens.textPrimary
                            )
                        )
                        IconButton(onClick = {
                            if (aiPrompt.isNotBlank()) {
                                onQuickAiPrompt(aiPrompt)
                                aiPrompt = ""
                            }
                        }) {
                            Icon(Icons.Default.Send, contentDescription = "Send prompt", tint = tokens.primary)
                        }
                    }
                }
                DesktopWidgetType.ARC_REACTOR -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clickable(onClick = onOpenReactor),
                        contentAlignment = Alignment.Center
                    ) {
                        UltronArcReactorCanvas(
                            config = reactorConfig,
                            powerState = ArcReactorPowerState.STANDBY,
                            audioLevel = 0.15f,
                            modifier = Modifier.size(58.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DesktopWidgetPickerDialog(
    onDismiss: () -> Unit,
    onAddWidget: (DesktopWidgetType) -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("ADD DESKTOP WIDGET", color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DesktopWidgetType.entries.forEach { wType ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                onAddWidget(wType)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.surfaceElevated,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(wType.title, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                            Text("${wType.defaultColSpan}x${wType.defaultRowSpan}  + ADD", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("CLOSE", color = tokens.primary) }
        }
    )
}
