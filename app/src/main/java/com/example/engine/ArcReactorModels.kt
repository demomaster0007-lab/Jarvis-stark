package com.example.engine

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class ArcReactorDesign(
    val title: String,
    val subtitle: String,
    val badge: String
) {
    CLASSIC_CIRCULAR("Classic Arc", "Layered metallic torus & cyan-white core", "CLASSIC"),
    MARK_PRECISION("Mark Precision", "10 radial emitter wedges & bevel rings", "MARK"),
    HEXAGONAL("Hex Chamber", "Chamfered hexagonal housing & prism core", "HEX"),
    QUANTUM("Quantum Gyro", "3-axis orbiting gyroscope energy rings", "QUANTUM"),
    PLASMA("Plasma Core", "High-energy field with shockwave particles", "PLASMA"),
    CYBER("Cyber Circuit", "Angular plates & illuminated circuit traces", "CYBER"),
    NANO("Nano Matrix", "Interlocking micro-blades in dual phases", "NANO"),
    HOLOGRAPHIC("Holographic", "Transparent telemetry rings & radar sweep", "HOLO"),
    ULTRON_SIGNATURE("ULTRON Signature", "Original titanium crown & crimson arcs", "ULTRON"),
    CUSTOM("Custom Core", "User-tuned shape, optics & energy FX", "CUSTOM")
}

enum class ArcReactorCustomShape(val label: String) {
    CIRCULAR("Circular"),
    HEX("Hexagon"),
    DIAMOND("Diamond"),
    HYBRID("Hybrid")
}

enum class ArcReactorPowerState(val label: String, val speedMultiplier: Float, val glowMultiplier: Float) {
    STANDBY("Standby", 0.45f, 0.55f),
    ACTIVE("Active", 1.0f, 1.0f),
    LISTENING("Listening", 1.35f, 1.2f),
    THINKING("Thinking", 2.15f, 1.3f),
    SPEAKING("Speaking", 1.65f, 1.35f),
    EXECUTING("Executing", 2.4f, 1.4f),
    HIGH_ACTIVITY("High Activity", 2.9f, 1.5f),
    WARNING("Warning", 1.8f, 1.35f),
    OFFLINE("Offline", 0f, 0.25f);

    companion object {
        fun fromRuntime(
            voiceState: VoiceCoreState,
            isThinking: Boolean,
            isExecuting: Boolean,
            isOnline: Boolean,
            hasError: Boolean
        ): ArcReactorPowerState = when {
            !isOnline && voiceState == VoiceCoreState.IDLE -> OFFLINE
            hasError || voiceState == VoiceCoreState.ERROR -> WARNING
            isExecuting -> EXECUTING
            voiceState == VoiceCoreState.SPEAKING -> SPEAKING
            voiceState == VoiceCoreState.LISTENING -> LISTENING
            isThinking || voiceState == VoiceCoreState.THINKING -> THINKING
            else -> ACTIVE
        }
    }
}

enum class ArcReactorDisplayMode(val label: String) {
    ALWAYS("Always Visible"),
    DASHBOARD_ONLY("Dashboard Only")
}

data class ArcReactorConfig(
    val design: ArcReactorDesign = ArcReactorDesign.ULTRON_SIGNATURE,
    val sizeDp: Float = 86f,
    val coreColorHex: Long = 0xFF00E5FF,
    val ringColorHex: Long = 0xFF1A7BFF,
    val glowIntensity: Float = 0.85f,
    val rotationSpeed: Float = 1.0f,
    val pulseSpeed: Float = 1.0f,
    val particleIntensity: Float = 0.75f,
    val electricArcIntensity: Float = 0.6f,
    val customShape: ArcReactorCustomShape = ArcReactorCustomShape.HYBRID,
    val backgroundAlpha: Float = 0.82f,
    val displayMode: ArcReactorDisplayMode = ArcReactorDisplayMode.ALWAYS,
    val presetName: String = "ULTRON Default",
    val coreBrightness: Float = 0.90f,
    val showParticles: Boolean = true,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f
) {
    val coreColor: Color get() = Color(coreColorHex.toInt())
    val ringColor: Color get() = Color(ringColorHex.toInt())

    fun toJson(): JSONObject = JSONObject().apply {
        put("design", design.name)
        put("sizeDp", sizeDp.toDouble())
        put("coreColorHex", coreColorHex)
        put("ringColorHex", ringColorHex)
        put("glowIntensity", glowIntensity.toDouble())
        put("rotationSpeed", rotationSpeed.toDouble())
        put("pulseSpeed", pulseSpeed.toDouble())
        put("particleIntensity", particleIntensity.toDouble())
        put("electricArcIntensity", electricArcIntensity.toDouble())
        put("customShape", customShape.name)
        put("backgroundAlpha", backgroundAlpha.toDouble())
        put("displayMode", displayMode.name)
        put("presetName", presetName)
        put("coreBrightness", coreBrightness.toDouble())
        put("showParticles", showParticles)
        put("offsetXDp", offsetXDp.toDouble())
        put("offsetYDp", offsetYDp.toDouble())
    }

    fun serialize(): String = toJson().toString()

    companion object {
        val DEFAULT = ArcReactorConfig()

        val BUILT_IN_COLOR_SWATCHES: List<Pair<String, Long>> = listOf(
            "Cyan" to 0xFF00E5FF,
            "Ice Blue" to 0xFF66F0FF,
            "Cobalt" to 0xFF2979FF,
            "Crimson" to 0xFFFF2A4B,
            "Amber" to 0xFFFFB300,
            "Emerald" to 0xFF00E676,
            "Violet" to 0xFFB388FF,
            "White" to 0xFFFFFFFF
        )

        fun deserialize(json: String?): ArcReactorConfig {
            if (json.isNullOrBlank()) return DEFAULT
            return runCatching {
                fromJson(JSONObject(json))
            }.getOrDefault(DEFAULT)
        }

        fun fromJson(o: JSONObject): ArcReactorConfig = ArcReactorConfig(
            design = runCatching { ArcReactorDesign.valueOf(o.optString("design")) }
                .getOrDefault(ArcReactorDesign.ULTRON_SIGNATURE),
            sizeDp = o.optDouble("sizeDp", 86.0).toFloat().coerceIn(52f, 300f),
            coreColorHex = o.optLong("coreColorHex", 0xFF00E5FF),
            ringColorHex = o.optLong("ringColorHex", 0xFF1A7BFF),
            glowIntensity = o.optDouble("glowIntensity", 0.85).toFloat().coerceIn(0f, 1.5f),
            rotationSpeed = o.optDouble("rotationSpeed", 1.0).toFloat().coerceIn(0.2f, 2.5f),
            pulseSpeed = o.optDouble("pulseSpeed", 1.0).toFloat().coerceIn(0.2f, 2.5f),
            particleIntensity = o.optDouble("particleIntensity", 0.75).toFloat().coerceIn(0f, 1.0f),
            electricArcIntensity = o.optDouble("electricArcIntensity", 0.6).toFloat().coerceIn(0f, 1.0f),
            customShape = runCatching { ArcReactorCustomShape.valueOf(o.optString("customShape")) }
                .getOrDefault(ArcReactorCustomShape.HYBRID),
            backgroundAlpha = o.optDouble("backgroundAlpha", 0.82).toFloat().coerceIn(0f, 1f),
            displayMode = runCatching { ArcReactorDisplayMode.valueOf(o.optString("displayMode")) }
                .getOrDefault(ArcReactorDisplayMode.ALWAYS),
            presetName = o.optString("presetName", "Custom"),
            coreBrightness = o.optDouble("coreBrightness", 0.90).toFloat().coerceIn(0.25f, 1.25f),
            showParticles = o.optBoolean("showParticles", true),
            offsetXDp = o.optDouble("offsetXDp", 0.0).toFloat().coerceIn(-48f, 48f),
            offsetYDp = o.optDouble("offsetYDp", 0.0).toFloat().coerceIn(-48f, 48f)
        )

        fun serializePresetList(list: List<ArcReactorConfig>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun deserializePresetList(json: String?): List<ArcReactorConfig> {
            if (json.isNullOrBlank()) return defaultPresets()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(defaultPresets()).ifEmpty { defaultPresets() }
        }

        fun defaultPresets(): List<ArcReactorConfig> = listOf(
            ArcReactorConfig(
                design = ArcReactorDesign.ULTRON_SIGNATURE,
                coreColorHex = 0xFF00E5FF,
                ringColorHex = 0xFFFF2A4B,
                presetName = "ULTRON Prime"
            ),
            ArcReactorConfig(
                design = ArcReactorDesign.CLASSIC_CIRCULAR,
                coreColorHex = 0xFF66F0FF,
                ringColorHex = 0xFF00B8D4,
                presetName = "Classic Cyan"
            ),
            ArcReactorConfig(
                design = ArcReactorDesign.QUANTUM,
                coreColorHex = 0xFFB388FF,
                ringColorHex = 0xFF00E5FF,
                rotationSpeed = 1.4f,
                presetName = "Quantum Drift"
            ),
            ArcReactorConfig(
                design = ArcReactorDesign.PLASMA,
                coreColorHex = 0xFF00E676,
                ringColorHex = 0xFF00B0FF,
                electricArcIntensity = 0.9f,
                particleIntensity = 1.0f,
                presetName = "Emerald Surge"
            )
        )
    }
}
