package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.view.Choreographer
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

enum class ThermalLevel(val label: String, val shouldThrottleEffects: Boolean) {
    NORMAL("Nominal", false),
    LIGHT("Warm (Light)", false),
    MODERATE("Warm (Moderate)", true),
    SEVERE("Hot (Throttling)", true),
    CRITICAL("Critical (Minimal)", true),
    UNKNOWN("Unavailable", false)
}

data class UltronPerformanceSnapshot(
    val currentFps: Float = 0f,
    val avgFrameMs: Float = 0f,
    val droppedFrames: Long = 0L,
    val sampledFrames: Long = 0L,
    val displayRefreshHz: Float = 60f,
    val maxSupportedRefreshHz: Float = 60f,
    val thermalLevel: ThermalLevel = ThermalLevel.UNKNOWN,
    val usedHeapMb: Long = 0L,
    val maxHeapMb: Long = 0L,
    val systemRamAvailMb: Long = 0L,
    val systemRamTotalMb: Long = 0L,
    val isLowMemory: Boolean = false,
    val activeWindowCount: Int = 0,
    val fpsHistory: List<Float> = emptyList(),
    val adaptiveQualityNote: String = "Standard rendering"
)

/**
 * Genuine runtime performance & thermal diagnostics engine:
 * - Choreographer frame timing (starts/stops cleanly with UI lifecycle)
 * - PowerManager thermal state (API 29+)
 * - ActivityManager & Runtime heap telemetry
 * - DisplayManager refresh rate inspection
 * Never fabricates unavailable hardware metrics (e.g., GPU %, per-app CPU clock).
 */
class UltronPerformanceEngine(private val context: Context) {

    private val _snapshot = MutableStateFlow(UltronPerformanceSnapshot())
    val snapshot: StateFlow<UltronPerformanceSnapshot> = _snapshot.asStateFlow()

    private var choreographerRunning = false
    private var lastFrameNs = 0L
    private var windowStartNs = 0L
    private var windowFrames = 0
    private var totalFrames = 0L
    private var totalDropped = 0L
    private var recentFrameMsSum = 0.0
    private val historyRing = ArrayDeque<Float>(60)

    private var activeWindowCount = 0

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerRunning) return
            if (lastFrameNs != 0L) {
                val deltaMs = (frameTimeNanos - lastFrameNs) / 1_000_000.0
                recentFrameMsSum += deltaMs
                windowFrames++
                totalFrames++
                val refreshHz = _snapshot.value.displayRefreshHz.coerceAtLeast(30f)
                val budgetMs = 1000.0 / refreshHz.toDouble()
                if (deltaMs > budgetMs * 1.35) {
                    totalDropped++
                }
            } else {
                windowStartNs = frameTimeNanos
            }
            lastFrameNs = frameTimeNanos

            val elapsedNs = frameTimeNanos - windowStartNs
            if (elapsedNs >= 500_000_000L && windowFrames > 0) {
                val fps = (windowFrames * 1_000_000_000.0 / elapsedNs).toFloat().coerceIn(0f, 240f)
                val avgMs = (recentFrameMsSum / windowFrames).toFloat().coerceAtLeast(0f)
                if (historyRing.size >= 60) historyRing.removeFirst()
                historyRing.addLast(fps)
                windowFrames = 0
                recentFrameMsSum = 0.0
                windowStartNs = frameTimeNanos
                publishSnapshot(measuredFps = fps, avgFrameMs = avgMs)
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun startFrameMonitoring() {
        if (choreographerRunning) return
        choreographerRunning = true
        lastFrameNs = 0L
        windowStartNs = 0L
        windowFrames = 0
        recentFrameMsSum = 0.0
        refreshNow()
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopFrameMonitoring() {
        if (!choreographerRunning) return
        choreographerRunning = false
        runCatching {
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    fun updateActiveWindowCount(count: Int) {
        activeWindowCount = count.coerceAtLeast(0)
        if (_snapshot.value.activeWindowCount != activeWindowCount) {
            _snapshot.value = _snapshot.value.copy(activeWindowCount = activeWindowCount)
        }
    }

    fun refreshNow() {
        publishSnapshot(
            measuredFps = _snapshot.value.currentFps,
            avgFrameMs = _snapshot.value.avgFrameMs
        )
    }

    private fun publishSnapshot(measuredFps: Float, avgFrameMs: Float) {
        val (curHz, maxHz) = readDisplayRefreshRates(context)
        val thermal = readThermalLevel(context)
        val mem = readMemoryPressure(context)
        val note = resolveAdaptiveQualityNote(thermal, mem.isLowMemory, maxHz)
        _snapshot.value = UltronPerformanceSnapshot(
            currentFps = (measuredFps * 10f).roundToInt() / 10f,
            avgFrameMs = (avgFrameMs * 10f).roundToInt() / 10f,
            droppedFrames = totalDropped,
            sampledFrames = totalFrames,
            displayRefreshHz = curHz,
            maxSupportedRefreshHz = maxHz,
            thermalLevel = thermal,
            usedHeapMb = mem.usedHeapMb,
            maxHeapMb = mem.maxHeapMb,
            systemRamAvailMb = mem.systemAvailMb,
            systemRamTotalMb = mem.systemTotalMb,
            isLowMemory = mem.isLowMemory,
            activeWindowCount = activeWindowCount,
            fpsHistory = historyRing.toList(),
            adaptiveQualityNote = note
        )
    }

    data class MemoryPressure(
        val usedHeapMb: Long,
        val maxHeapMb: Long,
        val systemAvailMb: Long,
        val systemTotalMb: Long,
        val isLowMemory: Boolean
    )

    companion object {
        fun readDisplayRefreshRates(context: Context): Pair<Float, Float> {
            return runCatching {
                val dm = context.getSystemService(DisplayManager::class.java)
                val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 60f to 60f
                val current = display.refreshRate.takeIf { it > 0f } ?: 60f
                val maxSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    display.supportedModes?.maxOfOrNull { it.refreshRate } ?: current
                } else {
                    current
                }
                current to maxSupported.coerceAtLeast(current)
            }.getOrDefault(60f to 60f)
        }

        fun readThermalLevel(context: Context): ThermalLevel {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ThermalLevel.UNKNOWN
            return runCatching {
                val pm = context.getSystemService(PowerManager::class.java) ?: return ThermalLevel.UNKNOWN
                when (pm.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NORMAL
                    PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
                    PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
                    PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
                    PowerManager.THERMAL_STATUS_CRITICAL,
                    PowerManager.THERMAL_STATUS_EMERGENCY,
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.CRITICAL
                    else -> ThermalLevel.UNKNOWN
                }
            }.getOrDefault(ThermalLevel.UNKNOWN)
        }

        fun readMemoryPressure(context: Context): MemoryPressure {
            val rt = Runtime.getRuntime()
            val usedHeapMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).coerceAtLeast(0L)
            val maxHeapMb = (rt.maxMemory() / (1024L * 1024L)).coerceAtLeast(1L)
            var availMb = 0L
            var totalMb = 0L
            var lowMem = false
            runCatching {
                val am = context.getSystemService(ActivityManager::class.java)
                if (am != null) {
                    val info = ActivityManager.MemoryInfo()
                    am.getMemoryInfo(info)
                    availMb = info.availMem / (1024L * 1024L)
                    totalMb = info.totalMem / (1024L * 1024L)
                    lowMem = info.lowMemory
                }
            }
            return MemoryPressure(usedHeapMb, maxHeapMb, availMb, totalMb, lowMem)
        }

        fun resolveAdaptiveQualityNote(
            thermal: ThermalLevel,
            lowMemory: Boolean,
            maxRefreshHz: Float
        ): String = when {
            thermal.shouldThrottleEffects -> "Thermal throttle active (${thermal.label}) — ambient HUD reduced"
            lowMemory -> "Low RAM detected — ambient effects scaled down"
            maxRefreshHz >= 115f -> "120Hz capable display detected"
            maxRefreshHz >= 85f -> "90Hz capable display detected"
            else -> "60Hz nominal frame pacing"
        }

        fun shouldThrottleVisualEffects(thermal: ThermalLevel, lowMemory: Boolean): Boolean {
            return thermal.shouldThrottleEffects || lowMemory
        }
    }
}
