package com.example.ui.components

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.engine.DeviceTelemetry
import com.example.engine.WeatherReport
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronThemeSpec
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UltronSecondaryPresentation(
    outerContext: Context,
    display: Display,
    private val lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    private val savedStateOwner: SavedStateRegistryOwner?,
    private val content: @Composable () -> Unit
) : Presentation(outerContext, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            if (savedStateOwner != null) {
                setViewTreeSavedStateRegistryOwner(savedStateOwner)
            }
            setContent(content)
        }
        setContentView(composeView)
    }
}

@Composable
fun UltronExternalDisplayHost(
    enabled: Boolean,
    targetDisplayId: Int?,
    themeSpec: UltronThemeSpec,
    desktopFontId: String,
    activeDesktopName: String,
    telemetry: DeviceTelemetry,
    weatherReport: WeatherReport?,
    reactorConfig: ArcReactorConfig,
    openWindowCount: Int
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val savedStateOwner = context as? SavedStateRegistryOwner

    DisposableEffect(enabled, targetDisplayId, activeDesktopName, telemetry, openWindowCount, themeSpec.id) {
        val presentation: UltronSecondaryPresentation? = if (enabled && targetDisplayId != null) {
            val dm = context.getSystemService(DisplayManager::class.java)
            val disp = dm?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
                ?.firstOrNull { it.displayId == targetDisplayId }
            if (disp != null) {
                runCatching {
                    UltronSecondaryPresentation(
                        outerContext = context,
                        display = disp,
                        lifecycleOwner = lifecycleOwner,
                        savedStateOwner = savedStateOwner
                    ) {
                        JarvisTheme(themeSpec = themeSpec, desktopFontId = desktopFontId) {
                            UltronSecondaryDisplayHud(
                                displayName = disp.name ?: "External Monitor",
                                activeDesktopName = activeDesktopName,
                                telemetry = telemetry,
                                weatherReport = weatherReport,
                                reactorConfig = reactorConfig,
                                openWindowCount = openWindowCount
                            )
                        }
                    }.also { it.show() }
                }.getOrNull()
            } else null
        } else null

        onDispose {
            runCatching { presentation?.dismiss() }
        }
    }
}

@Composable
private fun UltronSecondaryDisplayHud(
    displayName: String,
    activeDesktopName: String,
    telemetry: DeviceTelemetry,
    weatherReport: WeatherReport?,
    reactorConfig: ArcReactorConfig,
    openWindowCount: Int
) {
    val tokens = LocalUltronThemeTokens.current
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(10_000L)
        }
    }
    val timeStr = remember(nowMillis) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis)) }
    val dateStr = remember(nowMillis) { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date(nowMillis)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(listOf(tokens.background, tokens.secondaryBg))
            )
            .padding(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("ULTRON EXTENDED DESKTOP", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                    Text("$displayName • $activeDesktopName", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(timeStr, style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), color = tokens.textPrimary)
                    Text(dateStr, style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UltronArcReactorCanvas(
                    config = reactorConfig,
                    powerState = ArcReactorPowerState.STANDBY,
                    audioLevel = 0.2f,
                    modifier = Modifier.size(160.dp)
                )
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.surface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SYSTEM TELEMETRY", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                        Text("Battery: ${telemetry.batteryPercent}% (${telemetry.chargingSource})", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        Text("RAM Free: %.2f / %.2f GB".format(telemetry.ramAvailableGb, telemetry.ramTotalGb), style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        Text("Storage Free: %.1f / %.1f GB".format(telemetry.storageAvailableGb, telemetry.storageTotalGb), style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        Text("Network: ${telemetry.networkType} • Active Windows: $openWindowCount", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                        weatherReport?.let {
                            Spacer(Modifier.height(4.dp))
                            Text("Weather (${it.locationName}): %.0f°C, %s".format(it.temperatureC, it.condition), style = MaterialTheme.typography.bodySmall, color = tokens.primary)
                        }
                    }
                }
            }

            Text("THINK • ANALYZE • EXECUTE — ULTRON DESKTOP DISPLAY", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        }
    }
}
