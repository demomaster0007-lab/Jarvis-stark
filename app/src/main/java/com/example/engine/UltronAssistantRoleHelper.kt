package com.example.engine

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.service.UltronAccessibilityService
import com.example.service.UltronVoiceInteractionService
import com.example.service.JarvisAssistantService

data class AssistantReadinessSnapshot(
    val isDefaultAssistant: Boolean = false,
    val isVoiceInteractionServiceBound: Boolean = false,
    val hasMicPermission: Boolean = false,
    val hasPhonePermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasMediaStoragePermission: Boolean = false,
    val hasPostNotifications: Boolean = false,
    val hasWriteSettings: Boolean = false,
    val hasNotificationListener: Boolean = false,
    val hasAccessibility: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val isWakeServiceRunning: Boolean = false,
    val isManufacturerRestrictedOem: Boolean = false,
    val oemBrandLabel: String = "Android",
    val androidApiLevel: Int = Build.VERSION.SDK_INT
) {
    val essentialReadyCount: Int
        get() = listOf(
            isDefaultAssistant,
            hasMicPermission,
            hasPostNotifications
        ).count { it }

    val essentialTotalCount: Int get() = 3

    val fullReadyCount: Int
        get() = listOf(
            isDefaultAssistant,
            hasMicPermission,
            hasPhonePermission,
            hasContactsPermission,
            hasSmsPermission,
            hasCameraPermission,
            hasMediaStoragePermission,
            hasPostNotifications,
            hasWriteSettings,
            hasNotificationListener,
            hasOverlayPermission,
            hasAccessibility,
            isIgnoringBatteryOptimizations
        ).count { it }

    val fullTotalCount: Int get() = 13

    val missingLabels: List<String>
        get() = buildList {
            if (!isDefaultAssistant) add("Default Assistant")
            if (!hasMicPermission) add("Mic")
            if (!hasPhonePermission) add("Phone")
            if (!hasContactsPermission) add("Contacts")
            if (!hasSmsPermission) add("SMS")
            if (!hasCameraPermission) add("Camera")
            if (!hasMediaStoragePermission) add("Media/Storage")
            if (!hasPostNotifications) add("Notifications")
            if (!hasWriteSettings) add("Modify System Settings")
            if (!hasNotificationListener) add("Notification Access")
            if (!hasAccessibility) add("Accessibility")
            if (!hasOverlayPermission) add("Display Over Other Apps")
            if (!isIgnoringBatteryOptimizations) add("Ignore Battery Optimization")
        }
}

/**
 * Official Android Default Digital Assistant role & permission readiness helper.
 * Complies with Android 15 and Google Play policy (uses standard Settings intents,
 * no privileged REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission required).
 */
object UltronAssistantRoleHelper {
    const val EXTRA_ASSISTANT_LAUNCH = "com.example.extra.ASSISTANT_LAUNCH"
    const val EXTRA_VOICE_PROMPT = "com.example.extra.VOICE_PROMPT"
    const val EXTRA_SCREEN_CONTEXT = "com.example.extra.SCREEN_CONTEXT"
    const val EXTRA_OPEN_SETUP_WIZARD = "com.example.extra.OPEN_SETUP_WIZARD"
    const val EXTRA_START_LISTENING = "com.example.extra.START_LISTENING"

    private val restrictedOemKeywords = listOf(
        "realme", "oppo", "oneplus", "coloros",
        "xiaomi", "redmi", "poco", "vivo", "iqoo",
        "huawei", "honor", "infinix", "tecno"
    )

    fun detectOemBrand(): Pair<String, Boolean> {
        val raw = "${Build.MANUFACTURER.orEmpty()} ${Build.BRAND.orEmpty()}".trim()
        val lower = raw.lowercase()
        val restricted = restrictedOemKeywords.any { lower.contains(it) }
        val label = when {
            lower.contains("realme") -> "Realme UI"
            lower.contains("oppo") || lower.contains("coloros") -> "ColorOS"
            lower.contains("oneplus") -> "OxygenOS"
            lower.contains("xiaomi") || lower.contains("redmi") || lower.contains("poco") -> "HyperOS / MIUI"
            lower.contains("vivo") || lower.contains("iqoo") -> "FuntouchOS"
            lower.contains("samsung") -> "One UI"
            raw.isNotBlank() -> Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
            else -> "Android"
        }
        return label to restricted
    }

    fun isDefaultDigitalAssistant(context: Context): Boolean {
        val pkg = context.packageName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleHeld = runCatching {
                val rm = context.getSystemService(RoleManager::class.java)
                rm != null && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            }.getOrDefault(false)
            if (roleHeld) return true
        }
        val assistantSetting = runCatching {
            Settings.Secure.getString(context.contentResolver, "assistant").orEmpty()
        }.getOrDefault("")
        val voiceInteractionSetting = runCatching {
            Settings.Secure.getString(context.contentResolver, "voice_interaction_service").orEmpty()
        }.getOrDefault("")
        return assistantSetting.contains(pkg, ignoreCase = true) ||
            voiceInteractionSetting.contains(pkg, ignoreCase = true)
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        }.getOrDefault("")
        return enabled.contains(context.packageName, ignoreCase = true)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
    }

    fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasMediaStoragePermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ||
                hasPermission(context, Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun canWriteSettings(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

    fun snapshot(context: Context): AssistantReadinessSnapshot {
        val (brandLabel, isRestricted) = detectOemBrand()
        val hasMic = hasPermission(context, Manifest.permission.RECORD_AUDIO)
        val hasPhone = hasPermission(context, Manifest.permission.CALL_PHONE)
        val hasContacts = hasPermission(context, Manifest.permission.READ_CONTACTS)
        val hasSms = hasPermission(context, Manifest.permission.SEND_SMS)
        val hasCamera = hasPermission(context, Manifest.permission.CAMERA)
        val hasMedia = hasMediaStoragePermission(context)
        val hasPostNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        val hasWriteSettings = canWriteSettings(context)
        val hasOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

        return AssistantReadinessSnapshot(
            isDefaultAssistant = isDefaultDigitalAssistant(context),
            isVoiceInteractionServiceBound = UltronVoiceInteractionService.isBound.value,
            hasMicPermission = hasMic,
            hasPhonePermission = hasPhone,
            hasContactsPermission = hasContacts,
            hasSmsPermission = hasSms,
            hasCameraPermission = hasCamera,
            hasMediaStoragePermission = hasMedia,
            hasPostNotifications = hasPostNotif,
            hasWriteSettings = hasWriteSettings,
            hasNotificationListener = isNotificationListenerEnabled(context),
            hasAccessibility = UltronAccessibilityService.isConnected.value,
            hasOverlayPermission = hasOverlay,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
            isWakeServiceRunning = JarvisAssistantService.isRunning.value,
            isManufacturerRestrictedOem = isRestricted,
            oemBrandLabel = brandLabel,
            androidApiLevel = Build.VERSION.SDK_INT
        )
    }

    /**
     * Returns an official RoleManager intent for ROLE_ASSISTANT on Android 10+ when available.
     * Launch via ActivityResultLauncher; note many OEMs redirect to Default Digital Assistant settings.
     */
    fun createRoleRequestIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val rm = context.getSystemService(RoleManager::class.java) ?: return null
            if (!rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) || rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                return null
            }
            rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
        }.getOrNull()
    }

    fun openDefaultAssistantSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return launchFirstResolvable(context, candidates)
    }

    fun openNotificationListenerSettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        )

    fun openAccessibilitySettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        )

    fun openOverlaySettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                Intent(Settings.ACTION_SETTINGS)
            )
        )

    /**
     * Play-policy compliant battery optimization settings screen (requires no extra manifest permission).
     */
    fun openBatteryOptimizationSettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                Intent(Settings.ACTION_SETTINGS)
            )
        )

    fun openWriteSettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")),
                Intent(Settings.ACTION_SETTINGS)
            )
        )

    fun openTtsSettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(
                Intent("com.android.settings.TTS_SETTINGS"),
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        )

    fun openAppDetailsSettings(context: Context): Boolean =
        launchFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                Intent(Settings.ACTION_SETTINGS)
            )
        )

    private fun launchFirstResolvable(context: Context, intents: List<Intent>): Boolean {
        val pm = context.packageManager
        for (raw in intents) {
            val intent = Intent(raw).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { intent.resolveActivity(pm) != null }.getOrDefault(false)
            if (resolved) {
                val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                if (started) return true
            }
        }
        return false
    }
}
