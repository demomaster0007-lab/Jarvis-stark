package com.example.engine

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject

enum class FreeformCompatCategory(val code: String, val label: String) {
    A_NATIVE_FREEFORM("A", "Freeform Supported"),
    B_PARTIAL_ALT("B", "Partial / Multi-Window Alt"),
    C_UNSUPPORTED("C", "Restricted / Fullscreen Only"),
    UNTESTED("U", "Untested")
}

enum class FreeformLaunchStrategy(val label: String) {
    NATIVE_FREEFORM_BOUNDS_MODE("Native Freeform (Bounds + Mode 5)"),
    NATIVE_FREEFORM_BOUNDS("Native Freeform (Launch Bounds)"),
    MULTI_WINDOW_ADJACENT("Multi-Window Adjacent"),
    FULLSCREEN_FALLBACK("Standard Fullscreen Fallback"),
    FAILED("Launch Failed")
}

data class DeviceFreeformCapabilities(
    val apiLevel: Int,
    val androidRelease: String,
    val manufacturer: String,
    val model: String,
    val isRealmeOrOplus: Boolean,
    val hasFreeformFeature: Boolean,
    val devFreeformEnabled: Boolean,
    val forceResizableEnabled: Boolean,
    val nonResizableMultiWinEnabled: Boolean,
    val shizukuInstalled: Boolean,
    val overlayPermissionGranted: Boolean
) {
    val canAttemptNativeFreeform: Boolean
        get() = apiLevel >= Build.VERSION_CODES.N &&
            (hasFreeformFeature || devFreeformEnabled || forceResizableEnabled || nonResizableMultiWinEnabled || isRealmeOrOplus)

    val summaryText: String
        get() = buildString {
            append("$manufacturer $model • Android $androidRelease (API $apiLevel)")
            append(" | Freeform feature: ${if (hasFreeformFeature) "Yes" else "No"}")
            append(" | Dev Freeform: ${if (devFreeformEnabled) "On" else "Off"}")
            append(" | Force Resizable: ${if (forceResizableEnabled) "On" else "Off"}")
            if (isRealmeOrOplus) append(" | Realme UI / ColorOS policy active")
            if (shizukuInstalled) append(" | Shizuku detected")
        }
}

data class AppCompatRecord(
    val packageName: String,
    val appLabel: String,
    val isSystemApp: Boolean,
    val manifestResizeable: Boolean,
    val category: FreeformCompatCategory,
    val lastStrategy: FreeformLaunchStrategy,
    val lastNote: String,
    val lastTestedAtMs: Long,
    val savedLeftPct: Float = 0.14f,
    val savedTopPct: Float = 0.12f,
    val savedWidthPct: Float = 0.52f,
    val savedHeightPct: Float = 0.72f
)

data class FreeformLaunchReport(
    val launched: Boolean,
    val usedFreeform: Boolean,
    val usedMultiWindowAlt: Boolean = false,
    val strategy: FreeformLaunchStrategy = FreeformLaunchStrategy.FAILED,
    val compatCategory: FreeformCompatCategory = FreeformCompatCategory.UNTESTED,
    val message: String,
    val bounds: Rect? = null
)

/**
 * Persists per-app freeform compatibility test records and remembered window bounds locally.
 */
class FreeformCompatibilityStore(context: Context) {
    private val prefs = context.getSharedPreferences("ultron_freeform_compat_db", Context.MODE_PRIVATE)

    fun loadAll(): Map<String, AppCompatRecord> {
        val raw = prefs.getString(KEY_RECORDS, "[]").orEmpty()
        val out = LinkedHashMap<String, AppCompatRecord>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pkg = o.optString("pkg")
                if (pkg.isBlank()) continue
                out[pkg] = AppCompatRecord(
                    packageName = pkg,
                    appLabel = o.optString("label", pkg),
                    isSystemApp = o.optBoolean("sys", false),
                    manifestResizeable = o.optBoolean("resize", true),
                    category = runCatching { FreeformCompatCategory.valueOf(o.optString("cat")) }
                        .getOrDefault(FreeformCompatCategory.UNTESTED),
                    lastStrategy = runCatching { FreeformLaunchStrategy.valueOf(o.optString("strat")) }
                        .getOrDefault(FreeformLaunchStrategy.FAILED),
                    lastNote = o.optString("note", ""),
                    lastTestedAtMs = o.optLong("ts", 0L),
                    savedLeftPct = o.optDouble("lp", 0.14).toFloat(),
                    savedTopPct = o.optDouble("tp", 0.12).toFloat(),
                    savedWidthPct = o.optDouble("wp", 0.52).toFloat(),
                    savedHeightPct = o.optDouble("hp", 0.72).toFloat()
                )
            }
        }
        return out
    }

    fun upsert(record: AppCompatRecord) {
        val map = loadAll().toMutableMap()
        map[record.packageName] = record
        saveAll(map)
    }

    fun saveBoundsPct(packageName: String, leftPct: Float, topPct: Float, widthPct: Float, heightPct: Float) {
        val map = loadAll().toMutableMap()
        val existing = map[packageName] ?: return
        map[packageName] = existing.copy(
            savedLeftPct = leftPct.coerceIn(0f, 0.85f),
            savedTopPct = topPct.coerceIn(0f, 0.85f),
            savedWidthPct = widthPct.coerceIn(0.28f, 1.0f),
            savedHeightPct = heightPct.coerceIn(0.28f, 1.0f)
        )
        saveAll(map)
    }

    fun clear() {
        prefs.edit().remove(KEY_RECORDS).apply()
    }

    fun buildReportText(caps: DeviceFreeformCapabilities): String {
        val records = loadAll().values.sortedBy { it.appLabel.lowercase() }
        val catA = records.filter { it.category == FreeformCompatCategory.A_NATIVE_FREEFORM }
        val catB = records.filter { it.category == FreeformCompatCategory.B_PARTIAL_ALT }
        val catC = records.filter { it.category == FreeformCompatCategory.C_UNSUPPORTED }
        return buildString {
            appendLine("ULTRON Freeform Compatibility Report")
            appendLine(caps.summaryText)
            appendLine("NOTE: Automated device tests cannot verify final visual window framing inside third-party ROM compositors; entries reflect actual Android API launch outcomes.")
            appendLine()
            appendLine("CATEGORY A — Freeform Launch Accepted (${catA.size})")
            if (catA.isEmpty()) appendLine("- None tested yet")
            catA.forEach { appendLine("- ${it.appLabel} (${it.packageName}) | ${it.lastStrategy.label} | ${it.lastNote}") }
            appendLine()
            appendLine("CATEGORY B — Partial / Multi-Window Alternative (${catB.size})")
            if (catB.isEmpty()) appendLine("- None tested yet")
            catB.forEach { appendLine("- ${it.appLabel} (${it.packageName}) | ${it.lastStrategy.label} | ${it.lastNote}") }
            appendLine()
            appendLine("CATEGORY C — Restricted / Fullscreen Only (${catC.size})")
            if (catC.isEmpty()) appendLine("- None tested yet")
            catC.forEach { appendLine("- ${it.appLabel} (${it.packageName}) | ${it.lastStrategy.label} | ${it.lastNote}") }
        }
    }

    private fun saveAll(map: Map<String, AppCompatRecord>) {
        val arr = JSONArray()
        map.values.forEach { r ->
            arr.put(JSONObject().apply {
                put("pkg", r.packageName)
                put("label", r.appLabel)
                put("sys", r.isSystemApp)
                put("resize", r.manifestResizeable)
                put("cat", r.category.name)
                put("strat", r.lastStrategy.name)
                put("note", r.lastNote)
                put("ts", r.lastTestedAtMs)
                put("lp", r.savedLeftPct.toDouble())
                put("tp", r.savedTopPct.toDouble())
                put("wp", r.savedWidthPct.toDouble())
                put("hp", r.savedHeightPct.toDouble())
            })
        }
        prefs.edit().putString(KEY_RECORDS, arr.toString()).apply()
    }

    companion object {
        private const val KEY_RECORDS = "records_json"
    }
}

object FreeformWindowHelper {

    fun inspectCapabilities(context: Context): DeviceFreeformCapabilities {
        val pm = context.packageManager
        val cr = context.contentResolver
        val mfr = Build.MANUFACTURER.orEmpty()
        val isRealmeOrOplus = listOf("realme", "oppo", "oneplus", "oplus").any { it in mfr.lowercase() }
        val hasFeature = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            pm.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val devFreeform = runCatching {
            Settings.Global.getInt(cr, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        val forceResizable = runCatching {
            Settings.Global.getInt(cr, "force_resizable_activities", 0) == 1
        }.getOrDefault(false)
        val nonResizableMw = runCatching {
            Settings.Global.getInt(cr, "enable_non_resizable_multi_window", 0) == 1
        }.getOrDefault(false)
        val shizukuInstalled = runCatching {
            pm.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        val overlayGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        return DeviceFreeformCapabilities(
            apiLevel = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            manufacturer = mfr,
            model = Build.MODEL.orEmpty(),
            isRealmeOrOplus = isRealmeOrOplus,
            hasFreeformFeature = hasFeature,
            devFreeformEnabled = devFreeform,
            forceResizableEnabled = forceResizable,
            nonResizableMultiWinEnabled = nonResizableMw,
            shizukuInstalled = shizukuInstalled,
            overlayPermissionGranted = overlayGranted
        )
    }

    fun isFreeformSupported(context: Context): Boolean {
        return inspectCapabilities(context).canAttemptNativeFreeform
    }

    /**
     * Checks Android ActivityInfo.resizeMode flags without using undocumented hidden APIs.
     */
    fun classifyManifestResizeable(resizeMode: Int): Boolean {
        // ActivityInfo.RESIZE_MODE_UNRESIZEABLE == 0
        // RESIZE_MODE_RESIZEABLE_VIA_SDK_VERSION == 1
        // RESIZE_MODE_RESIZEABLE == 2
        // RESIZE_MODE_FORCE_RESIZEABLE == 4
        return resizeMode != 0
    }

    fun computeDefaultBounds(
        screenWidthPx: Int,
        screenHeightPx: Int,
        offsetIndex: Int = 0,
        savedLeftPct: Float? = null,
        savedTopPct: Float? = null,
        savedWidthPct: Float? = null,
        savedHeightPct: Float? = null
    ): Rect {
        val safeW = screenWidthPx.coerceAtLeast(320)
        val safeH = screenHeightPx.coerceAtLeast(320)
        val wPct = (savedWidthPct ?: 0.54f).coerceIn(0.32f, 0.94f)
        val hPct = (savedHeightPct ?: 0.72f).coerceIn(0.32f, 0.92f)
        val w = (safeW * wPct).toInt().coerceAtLeast(minOf(420, safeW))
        val h = (safeH * hPct).toInt().coerceAtLeast(minOf(360, safeH))
        val shift = (offsetIndex % 4) * 44
        val left = if (savedLeftPct != null) {
            (safeW * savedLeftPct).toInt()
        } else {
            (safeW - w) / 4 + shift
        }.coerceIn(0, (safeW - w).coerceAtLeast(0))
        val top = if (savedTopPct != null) {
            (safeH * savedTopPct).toInt()
        } else {
            (safeH - h) / 6 + shift
        }.coerceIn(0, (safeH - h).coerceAtLeast(0))
        return Rect(left, top, (left + w).coerceAtMost(safeW), (top + h).coerceAtMost(safeH))
    }

    /**
     * Multi-strategy genuine Android app launcher.
     * Never wraps a native Android app inside a fake WebView or silently replaces it.
     */
    fun launchAppFloatingOrFallback(
        context: Context,
        packageName: String,
        appLabel: String,
        launcherActivity: String = "",
        offsetIndex: Int = 0,
        savedRecord: AppCompatRecord? = null,
        onRecordUpdated: ((AppCompatRecord) -> Unit)? = null
    ): FreeformLaunchReport {
        val pm = context.packageManager
        val baseIntent = buildLaunchIntent(pm, packageName, launcherActivity)
            ?: return FreeformLaunchReport(
                launched = false,
                usedFreeform = false,
                strategy = FreeformLaunchStrategy.FAILED,
                compatCategory = FreeformCompatCategory.C_UNSUPPORTED,
                message = "$appLabel has no launchable activity exposed to ULTRON."
            )

        val caps = inspectCapabilities(context)
        val isSys = runCatching {
            val ai = pm.getApplicationInfo(packageName, 0)
            (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
        }.getOrDefault(savedRecord?.isSystemApp ?: false)
        val manifestResizeable = runCatching {
            val comp = baseIntent.component ?: pm.getLaunchIntentForPackage(packageName)?.component
            if (comp != null) {
                val info = pm.getActivityInfo(comp, 0)
                classifyManifestResizeable(readResizeModeSafe(info))
            } else true
        }.getOrDefault(savedRecord?.manifestResizeable ?: true)

        val dm = context.resources.displayMetrics
        val bounds = computeDefaultBounds(
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            offsetIndex = offsetIndex,
            savedLeftPct = savedRecord?.savedLeftPct,
            savedTopPct = savedRecord?.savedTopPct,
            savedWidthPct = savedRecord?.savedWidthPct,
            savedHeightPct = savedRecord?.savedHeightPct
        )

        val canForceNonResizeable = caps.forceResizableEnabled || caps.nonResizableMultiWinEnabled

        // Strategy 1: Explicit bounds + reflective WINDOWING_MODE_FREEFORM (5), NO LAUNCH_ADJACENT
        if (caps.canAttemptNativeFreeform && (manifestResizeable || canForceNonResizeable)) {
            val attempt1 = runCatching {
                val intent = Intent(baseIntent).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                }
                val options = ActivityOptions.makeBasic()
                options.setLaunchBounds(bounds)
                val modeSet = runCatching {
                    val m = ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    m.invoke(options, 5)
                    true
                }.getOrDefault(false)
                if (!modeSet) error("setLaunchWindowingMode unavailable")
                context.startActivity(intent, options.toBundle())
                true
            }.getOrDefault(false)

            if (attempt1) {
                val note = if (caps.hasFreeformFeature || caps.devFreeformEnabled) {
                    "Freeform bounds + mode 5 dispatched (ROM/app decides final frame)."
                } else {
                    "Dispatched on ${caps.manufacturer} without OS freeform flag enabled; enable Developer Options -> Freeform windows if app opened fullscreen."
                }
                val cat = if (caps.hasFreeformFeature || caps.devFreeformEnabled) {
                    FreeformCompatCategory.A_NATIVE_FREEFORM
                } else {
                    FreeformCompatCategory.B_PARTIAL_ALT
                }
                onRecordUpdated?.invoke(
                    AppCompatRecord(
                        packageName = packageName,
                        appLabel = appLabel,
                        isSystemApp = isSys,
                        manifestResizeable = manifestResizeable,
                        category = cat,
                        lastStrategy = FreeformLaunchStrategy.NATIVE_FREEFORM_BOUNDS_MODE,
                        lastNote = note,
                        lastTestedAtMs = System.currentTimeMillis()
                    )
                )
                return FreeformLaunchReport(
                    launched = true,
                    usedFreeform = true,
                    strategy = FreeformLaunchStrategy.NATIVE_FREEFORM_BOUNDS_MODE,
                    compatCategory = cat,
                    message = "Requested native freeform window for $appLabel. $note",
                    bounds = bounds
                )
            }

            // Strategy 2: Official API 24+ ActivityOptions.setLaunchBounds() without hidden mode reflection
            val attempt2 = runCatching {
                val intent = Intent(baseIntent).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                }
                val options = ActivityOptions.makeBasic()
                options.setLaunchBounds(bounds)
                context.startActivity(intent, options.toBundle())
                true
            }.getOrDefault(false)

            if (attempt2) {
                val note = "Launched via official setLaunchBounds() hint."
                onRecordUpdated?.invoke(
                    AppCompatRecord(
                        packageName = packageName,
                        appLabel = appLabel,
                        isSystemApp = isSys,
                        manifestResizeable = manifestResizeable,
                        category = FreeformCompatCategory.B_PARTIAL_ALT,
                        lastStrategy = FreeformLaunchStrategy.NATIVE_FREEFORM_BOUNDS,
                        lastNote = note,
                        lastTestedAtMs = System.currentTimeMillis()
                    )
                )
                return FreeformLaunchReport(
                    launched = true,
                    usedFreeform = true,
                    usedMultiWindowAlt = true,
                    strategy = FreeformLaunchStrategy.NATIVE_FREEFORM_BOUNDS,
                    compatCategory = FreeformCompatCategory.B_PARTIAL_ALT,
                    message = "Opened $appLabel with Android launch bounds hint.",
                    bounds = bounds
                )
            }
        }

        // Strategy 3: Official Multi-Window Adjacent fallback (split-screen / companion pane)
        if (manifestResizeable || canForceNonResizeable) {
            val attempt3 = runCatching {
                val intent = Intent(baseIntent).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)

            if (attempt3) {
                val note = if (!caps.canAttemptNativeFreeform) {
                    "Device freeform disabled; launched via multi-window adjacent mode."
                } else {
                    "Freeform blocked; fell back to multi-window adjacent mode."
                }
                onRecordUpdated?.invoke(
                    AppCompatRecord(
                        packageName = packageName,
                        appLabel = appLabel,
                        isSystemApp = isSys,
                        manifestResizeable = manifestResizeable,
                        category = FreeformCompatCategory.B_PARTIAL_ALT,
                        lastStrategy = FreeformLaunchStrategy.MULTI_WINDOW_ADJACENT,
                        lastNote = note,
                        lastTestedAtMs = System.currentTimeMillis()
                    )
                )
                return FreeformLaunchReport(
                    launched = true,
                    usedFreeform = false,
                    usedMultiWindowAlt = true,
                    strategy = FreeformLaunchStrategy.MULTI_WINDOW_ADJACENT,
                    compatCategory = FreeformCompatCategory.B_PARTIAL_ALT,
                    message = "Opened $appLabel in multi-window adjacent mode. $note"
                )
            }
        }

        // Strategy 4: Honest fullscreen fallback
        val startedNormal = runCatching {
            val intent = Intent(baseIntent).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        return if (startedNormal) {
            val reason = when {
                !manifestResizeable && !canForceNonResizeable ->
                    "$appLabel declares itself non-resizeable. Enable 'Force activities to be resizable' in Developer Options to retry."
                !caps.devFreeformEnabled && !caps.hasFreeformFeature ->
                    "Enable Developer Options -> Freeform windows on Android 15 / Realme UI to unlock native floating launch."
                else ->
                    "Android / $appLabel restricted floating window mode."
            }
            onRecordUpdated?.invoke(
                AppCompatRecord(
                    packageName = packageName,
                    appLabel = appLabel,
                    isSystemApp = isSys,
                    manifestResizeable = manifestResizeable,
                    category = FreeformCompatCategory.C_UNSUPPORTED,
                    lastStrategy = FreeformLaunchStrategy.FULLSCREEN_FALLBACK,
                    lastNote = reason,
                    lastTestedAtMs = System.currentTimeMillis()
                )
            )
            FreeformLaunchReport(
                launched = true,
                usedFreeform = false,
                strategy = FreeformLaunchStrategy.FULLSCREEN_FALLBACK,
                compatCategory = FreeformCompatCategory.C_UNSUPPORTED,
                message = "Opened $appLabel fullscreen. $reason"
            )
        } else {
            FreeformLaunchReport(
                launched = false,
                usedFreeform = false,
                strategy = FreeformLaunchStrategy.FAILED,
                compatCategory = FreeformCompatCategory.C_UNSUPPORTED,
                message = "Failed to launch $appLabel."
            )
        }
    }

    private fun buildLaunchIntent(pm: PackageManager, packageName: String, launcherActivity: String): Intent? {
        if (launcherActivity.isNotBlank()) {
            val explicit = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, launcherActivity)
            }
            if (explicit.resolveActivity(pm) != null) return explicit
        }
        return pm.getLaunchIntentForPackage(packageName)
    }

    internal fun readResizeModeSafe(info: ActivityInfo): Int {
        return runCatching {
            val field = ActivityInfo::class.java.getDeclaredField("resizeMode")
            field.isAccessible = true
            field.getInt(info)
        }.getOrDefault(2) // Default assume resizeable unless manifest explicitly sets 0
    }
}
