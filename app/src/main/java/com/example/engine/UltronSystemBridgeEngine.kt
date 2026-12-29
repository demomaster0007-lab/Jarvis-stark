package com.example.engine

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class UltronOperatingMode(
    val id: String,
    val title: String,
    val subtitle: String
) {
    STANDARD(
        id = "STANDARD",
        title = "Mode A · Standard",
        subtitle = "Official Android Intents, SAF storage, Camera/Mic, Firebase AI & OAuth APIs"
    ),
    ADVANCED(
        id = "ADVANCED",
        title = "Mode B · Advanced",
        subtitle = "Accessibility UI automation, Notification intelligence, Overlays & Shizuku/ADB bridge"
    ),
    ROOT(
        id = "ROOT",
        title = "Mode C · Root",
        subtitle = "Verified su (uid=0) shell access — active only on genuinely rooted & user-confirmed devices"
    );

    companion object {
        fun fromId(id: String): UltronOperatingMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STANDARD
    }
}

enum class CapabilityAvailability(val label: String) {
    AVAILABLE("Available"),
    AWAITING_PERMISSION("Permission Required"),
    REQUIRES_SHIZUKU("Requires Shizuku / ADB"),
    REQUIRES_ROOT("Requires Verified Root"),
    BLOCKED_BY_OS_POLICY("Restricted by Android OS")
}

data class SystemCapabilityEntry(
    val id: String,
    val name: String,
    val category: String,
    val requiredMode: UltronOperatingMode,
    val status: CapabilityAvailability,
    val detail: String
)

data class ShizukuBridgeInfo(
    val packageInstalled: Boolean = false,
    val versionName: String = "",
    val adbDebuggingEnabled: Boolean = false,
    val developerOptionsEnabled: Boolean = false,
    val detail: String = ""
)

data class RootVerificationResult(
    val suBinaryFound: Boolean = false,
    val suBinaryPath: String = "",
    val rootGrantedUidZero: Boolean = false,
    val userOptInConfirmed: Boolean = false,
    val summary: String = ""
)

data class SystemBridgeReport(
    val activeMode: UltronOperatingMode = UltronOperatingMode.STANDARD,
    val shizuku: ShizukuBridgeInfo = ShizukuBridgeInfo(),
    val root: RootVerificationResult = RootVerificationResult(),
    val capabilities: List<SystemCapabilityEntry> = emptyList()
)

/**
 * Genuine Android System Access Bridge for Mode A (Standard), Mode B (Advanced), and Mode C (Root).
 * Strictly reports real hardware/OS/permission state and never simulates Root or Shizuku privileges.
 */
object UltronSystemBridgeEngine {

    private val knownSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/vendor/bin/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su"
    )

    fun detectSuBinaryPath(): String? {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return null
        }
        return knownSuPaths.firstOrNull { path ->
            runCatching { File(path).let { it.exists() && it.canExecute() } }.getOrDefault(false)
        }
    }

    fun inspectShizukuAndAdb(context: Context): ShizukuBridgeInfo {
        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("moe.shizuku.privileged.api", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("moe.shizuku.privileged.api", 0)
            }
        }.getOrNull()

        val adbEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        val devEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrDefault(false)

        val detail = buildString {
            if (pkgInfo != null) {
                append("Shizuku installed (v${pkgInfo.versionName ?: "?"}). ")
            } else {
                append("Shizuku not installed. ")
            }
            append(if (adbEnabled) "USB/Wireless Debugging enabled." else "ADB debugging off.")
        }

        return ShizukuBridgeInfo(
            packageInstalled = pkgInfo != null,
            versionName = pkgInfo?.versionName ?: "",
            adbDebuggingEnabled = adbEnabled,
            developerOptionsEnabled = devEnabled,
            detail = detail
        )
    }

    suspend fun verifyRealRootAccess(userOptInConfirmed: Boolean): RootVerificationResult =
        withContext(Dispatchers.IO) {
            val suPath = detectSuBinaryPath()
            if (suPath == null) {
                return@withContext RootVerificationResult(
                    suBinaryFound = false,
                    suBinaryPath = "",
                    rootGrantedUidZero = false,
                    userOptInConfirmed = userOptInConfirmed,
                    summary = "Device is non-rooted (no su binary found on Android 15 system partitions)."
                )
            }
            if (!userOptInConfirmed) {
                return@withContext RootVerificationResult(
                    suBinaryFound = true,
                    suBinaryPath = suPath,
                    rootGrantedUidZero = false,
                    userOptInConfirmed = false,
                    summary = "su binary found at $suPath, awaiting explicit user confirmation to test uid=0."
                )
            }

            val idOutput = runCatching {
                val process = ProcessBuilder(suPath, "-c", "id")
                    .redirectErrorStream(true)
                    .start()
                val text = process.inputStream.bufferedReader().readText().trim()
                val code = process.waitFor()
                code to text
            }.getOrNull()

            val uidZero = idOutput != null && idOutput.first == 0 && idOutput.second.contains("uid=0")
            RootVerificationResult(
                suBinaryFound = true,
                suBinaryPath = suPath,
                rootGrantedUidZero = uidZero,
                userOptInConfirmed = true,
                summary = if (uidZero) {
                    "Verified real root shell (uid=0) via $suPath."
                } else {
                    "Root binary present at $suPath, but su permission was denied or uid=0 not granted."
                }
            )
        }

    suspend fun runControlledRootCommand(
        command: String,
        rootVerified: RootVerificationResult
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!rootVerified.suBinaryFound || !rootVerified.rootGrantedUidZero || !rootVerified.userOptInConfirmed) {
            return@withContext false to "Mode C (Root) is not active or device is unrooted."
        }
        val clean = command.trim()
        val blockedPatterns = listOf("rm -rf /", "mkfs", "dd if=", "> /dev/block", "reboot bootloader")
        if (blockedPatterns.any { clean.lowercase().contains(it) }) {
            return@withContext false to "Blocked potentially destructive low-level command by ULTRON safety policy."
        }
        return@withContext runCatching {
            val process = ProcessBuilder(rootVerified.suBinaryPath, "-c", clean)
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.bufferedReader().readText().trim().take(2000)
            val exit = process.waitFor()
            (exit == 0) to (if (out.isBlank()) "Exit code $exit" else out)
        }.getOrElse { e ->
            false to "Root execution error: ${e.message}"
        }
    }

    fun buildCapabilityMatrix(
        requestedMode: UltronOperatingMode,
        snapshot: DeviceTelemetry,
        shizuku: ShizukuBridgeInfo,
        root: RootVerificationResult,
        secureVaultReady: Boolean,
        oauthConnectedCount: Int
    ): SystemBridgeReport {
        val effectiveMode = when (requestedMode) {
            UltronOperatingMode.ROOT ->
                if (root.rootGrantedUidZero && root.userOptInConfirmed) UltronOperatingMode.ROOT
                else UltronOperatingMode.ADVANCED
            else -> requestedMode
        }

        val entries = listOf(
            SystemCapabilityEntry(
                id = "intents_saf",
                name = "App Launch, Deep Links & SAF Files",
                category = "Standard OS",
                requiredMode = UltronOperatingMode.STANDARD,
                status = CapabilityAvailability.AVAILABLE,
                detail = "Intent routing, Media3 player, and DocumentsContract SAF locate/rename/move ready."
            ),
            SystemCapabilityEntry(
                id = "voice_camera",
                name = "Microphone Voice & CameraX Vision",
                category = "Hardware",
                requiredMode = UltronOperatingMode.STANDARD,
                status = if (snapshot.hasMicPermission && snapshot.hasCameraPermission) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.AWAITING_PERMISSION,
                detail = "Mic: ${if (snapshot.hasMicPermission) "Granted" else "Needed"} · Camera: ${if (snapshot.hasCameraPermission) "Granted" else "Needed"}"
            ),
            SystemCapabilityEntry(
                id = "accessibility_ui",
                name = "UI Tree Inspection, Scroll & Tap/Drag",
                category = "Automation",
                requiredMode = UltronOperatingMode.ADVANCED,
                status = if (effectiveMode == UltronOperatingMode.STANDARD) {
                    CapabilityAvailability.AWAITING_PERMISSION
                } else if (snapshot.isAccessibilityEnabled) {
                    CapabilityAvailability.AVAILABLE
                } else {
                    CapabilityAvailability.AWAITING_PERMISSION
                },
                detail = if (snapshot.isAccessibilityEnabled) "Accessibility Service connected on UI tree"
                else "Enable ULTRON Accessibility Service in Android Settings"
            ),
            SystemCapabilityEntry(
                id = "notification_listener",
                name = "Notification Intelligence & Reply Readout",
                category = "System",
                requiredMode = UltronOperatingMode.ADVANCED,
                status = if (snapshot.hasNotificationListener) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.AWAITING_PERMISSION,
                detail = if (snapshot.hasNotificationListener) "Notification listener active (OTP guarded)"
                else "Grant Notification Access to read incoming alerts"
            ),
            SystemCapabilityEntry(
                id = "floating_overlay",
                name = "System Overlay, Floating Windows & PiP",
                category = "Multitasking",
                requiredMode = UltronOperatingMode.ADVANCED,
                status = if (snapshot.canDrawOverlays) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.AWAITING_PERMISSION,
                detail = "Overlay: ${if (snapshot.canDrawOverlays) "Granted" else "Optional"} · Android Freeform/PiP active"
            ),
            SystemCapabilityEntry(
                id = "write_settings",
                name = "Screen Brightness & System Controls",
                category = "System",
                requiredMode = UltronOperatingMode.STANDARD,
                status = if (snapshot.canWriteSettings) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.AWAITING_PERMISSION,
                detail = "Wi-Fi/Bluetooth toggles route to Android 15 Settings Panels by OS design."
            ),
            SystemCapabilityEntry(
                id = "keystore_vault",
                name = "Keystore AES-256-GCM Secret Vault",
                category = "Security",
                requiredMode = UltronOperatingMode.STANDARD,
                status = if (secureVaultReady) CapabilityAvailability.AVAILABLE else CapabilityAvailability.AWAITING_PERMISSION,
                detail = if (secureVaultReady) "Hardware-backed AndroidKeyStore cipher initialized" else "Initializing KeyStore"
            ),
            SystemCapabilityEntry(
                id = "oauth_apis",
                name = "Official OAuth 2.0 Cloud APIs",
                category = "Integrations",
                requiredMode = UltronOperatingMode.STANDARD,
                status = CapabilityAvailability.AVAILABLE,
                detail = "$oauthConnectedCount connected service(s) via PKCE & encrypted token storage."
            ),
            SystemCapabilityEntry(
                id = "shizuku_bridge",
                name = "Shizuku / ADB Diagnostics Bridge",
                category = "Advanced Bridge",
                requiredMode = UltronOperatingMode.ADVANCED,
                status = if (shizuku.packageInstalled && shizuku.adbDebuggingEnabled) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.REQUIRES_SHIZUKU,
                detail = shizuku.detail
            ),
            SystemCapabilityEntry(
                id = "root_shell",
                name = "Verified Root Shell (uid=0)",
                category = "Root Bridge",
                requiredMode = UltronOperatingMode.ROOT,
                status = if (root.rootGrantedUidZero && root.userOptInConfirmed) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.REQUIRES_ROOT,
                detail = root.summary
            ),
            SystemCapabilityEntry(
                id = "os_security_boundary",
                name = "Silent Background Force-Install / Lock Bypass",
                category = "OS Policy",
                requiredMode = UltronOperatingMode.ROOT,
                status = if (root.rootGrantedUidZero) CapabilityAvailability.AVAILABLE
                else CapabilityAvailability.BLOCKED_BY_OS_POLICY,
                detail = "Android 15 sandboxing blocks silent app/system changes without verified Root/DeviceOwner."
            ),
            SystemCapabilityEntry(
                id = "account_auth_boundary",
                name = "OTP / 2FA / Password Security Bypass",
                category = "Safety Policy",
                requiredMode = UltronOperatingMode.STANDARD,
                status = CapabilityAvailability.BLOCKED_BY_OS_POLICY,
                detail = "Strictly disabled by ULTRON security architecture; user authentication is always required."
            )
        )

        return SystemBridgeReport(
            activeMode = effectiveMode,
            shizuku = shizuku,
            root = root,
            capabilities = entries
        )
    }
}
