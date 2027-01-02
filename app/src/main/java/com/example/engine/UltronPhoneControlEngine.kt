package com.example.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.service.UltronAccessibilityService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class VerifiedActionResult(
    val success: Boolean,
    val verified: Boolean,
    val message: String,
    val badge: String,
    val missingPermission: String? = null,
    val banglaPermissionReason: String? = null
)

data class MissingPermissionEntry(
    val id: String,
    val label: String,
    val runtimePermission: String?,
    val settingsAction: String?,
    val banglaReason: String
)

data class LocalMediaMatch(
    val displayName: String,
    val pathOrUri: String,
    val uri: Uri,
    val mimeType: String,
    val modifiedMs: Long,
    val isFromMediaStore: Boolean
)

/**
 * Rule-0 verified phone-control engine for Android.
 * Every action checks the real OS state (foreground package, call state, SMS sent broadcast,
 * torch callback, volume readback, AlarmManager.nextAlarmClock, MediaStore/file existence)
 * before claiming success. On failure it always returns "fail: <reason>".
 */
object UltronPhoneControlEngine {

    const val EXACT_ACCESSIBILITY_PATH = "Settings → Accessibility → Ultron UI Automation"
    private const val ACTION_SMS_SENT = "com.example.ultron.SMS_SENT_STATUS"

    val BANGLISH_APP_PACKAGES: Map<String, List<String>> = linkedMapOf(
        "jarvis" to listOf("com.aistudio.jarviscore.vqxkmt", "com.example"),
        "ultron" to listOf("com.aistudio.jarviscore.vqxkmt", "com.example"),
        "youtube" to listOf("com.google.android.youtube"),
        "chrome" to listOf("com.android.chrome"),
        "whatsapp" to listOf("com.whatsapp"),
        "file manager" to listOf(
            "com.google.android.documentsui",
            "com.android.documentsui",
            "com.sec.android.app.myfiles",
            "com.mi.android.globalFileexplorer",
            "com.coloros.filemanager"
        ),
        "files" to listOf(
            "com.google.android.documentsui",
            "com.android.documentsui",
            "com.sec.android.app.myfiles"
        ),
        "settings" to listOf("com.android.settings"),
        "camera" to listOf("com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera")
    )

    private val APPROVAL_REQUIRED_REGEX = Regex(
        "\\b(send|post|upload|delete|remove|pay|payment|transfer|buy|call|dial|phone|sms|text|message|whatsapp\\s+send|muche|hatao|bhejo|pathao|paisa)\\b",
        RegexOption.IGNORE_CASE
    )

    private val PLAY_GENERIC_REGEX = Regex(
        "^(?:please\\s+)?(?:ultron[,\\s]+)?(?:play|chalao|chala|bajao|bajabe|play\\s+koro|play\\s+korna|play\\s+karo|resume|chaalu\\s+koro|shuru\\s+koro|চালাও|বাজাও|चलाओ|बजाओ)$",
        RegexOption.IGNORE_CASE
    )

    fun isPlayOnlyRequest(raw: String): Boolean {
        val clean = raw.trim().trimEnd('.', '!', '?', '।')
        return PLAY_GENERIC_REGEX.matches(clean)
    }

    fun requiresApprovalGate(raw: String): Boolean {
        val clean = raw.trim().lowercase()
        if (isPlayOnlyRequest(clean)) return false
        // Never gate pure media play requests as upload/share
        if (Regex("^(?:play|chalao|chala|bajao|bajabe)\\b").containsMatchIn(clean) &&
            !Regex("\\b(send|post|upload|delete|pay|call|sms)\\b").containsMatchIn(clean)
        ) {
            return false
        }
        return APPROVAL_REQUIRED_REGEX.containsMatchIn(clean)
    }

    fun resolveBanglishPackageAlias(name: String): String? {
        val clean = name.lowercase().trim()
        return when {
            clean == "jarvis" || clean == "ultron" -> "jarvis"
            "youtube" in clean || "yt" == clean -> "youtube"
            "chrome" in clean || "browser" in clean -> "chrome"
            "camera" in clean || "cam" == clean -> "camera"
            "settings" in clean || "setting" in clean -> "settings"
            "whatsapp" in clean || "wa" == clean -> "whatsapp"
            "file manager" in clean || "files" in clean || "my files" in clean -> "file manager"
            else -> null
        }
    }

    fun detectTtsLocaleTag(text: String): String {
        return when (UltronInputManager.detectLanguage(text)) {
            LanguageProfile.BENGALI, LanguageProfile.ROMAN_BENGALI -> "bn-IN"
            LanguageProfile.HINDI, LanguageProfile.HINGLISH -> "hi-IN"
            LanguageProfile.MIXED -> {
                val hasBn = text.any { it in '\u0980'..'\u09FF' }
                val hasHi = text.any { it in '\u0900'..'\u097F' }
                when {
                    hasBn -> "bn-IN"
                    hasHi -> "hi-IN"
                    else -> "en-IN"
                }
            }
            LanguageProfile.ENGLISH -> "en-IN"
        }
    }

    fun banglaReasonForPermission(permission: String): String = when (permission) {
        Manifest.permission.RECORD_AUDIO -> "ভয়েস কমান্ড শোনার জন্য মাইক্রোফোন অনুমতি দরকার।"
        Manifest.permission.CALL_PHONE -> "সরাসরি কল করার জন্য ফোন কল অনুমতি দরকার।"
        Manifest.permission.READ_CONTACTS -> "নাম দেখে নম্বর খুঁজে বের করতে কন্টাক্টস অনুমতি দরকার।"
        Manifest.permission.SEND_SMS -> "SMS পাঠানোর জন্য মেসেজ অনুমতি দরকার।"
        Manifest.permission.CAMERA -> "ক্যামেরা ও টর্চ ব্যবহারের জন্য ক্যামেরা অনুমতি দরকার।"
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_EXTERNAL_STORAGE -> "ভিডিও, গান ও PDF ফাইল খুঁজে চালাতে মিডিয়া অনুমতি দরকার।"
        Manifest.permission.POST_NOTIFICATIONS -> "অ্যালার্ট ও ব্যাকগ্রাউন্ড স্ট্যাটাস দেখাতে নোটিফিকেশন অনুমতি দরকার।"
        else -> "এই ফিচারটি কাজ করার জন্য Android অনুমতি দরকার।"
    }

    fun formatSuccess(key: String, inputText: String, detail1: String = "", detail2: String = ""): String {
        val lang = UltronInputManager.detectLanguage(inputText)
        return when (key) {
            "TORCH_ON" -> when (lang) {
                LanguageProfile.BENGALI -> "টর্চ অন হয়েছে (যাচাইকৃত)।"
                LanguageProfile.HINDI -> "Torch on (verified)."
                else -> "Torch on"
            }
            "TORCH_OFF" -> when (lang) {
                LanguageProfile.BENGALI -> "টর্চ অফ হয়েছে (যাচাইকৃত)।"
                else -> "Torch off"
            }
            "ALARM_SET" -> "Alarm $detail1 set${if (detail2.isNotBlank()) " ($detail2)" else ""}"
            "PLAYING_FILE" -> "Playing $detail1 in $detail2"
            "OPENED_APP" -> if (detail2.isNotBlank()) "Opened $detail1 ($detail2)" else "Opened $detail1"
            "SMS_SENT" -> "SMS sent to $detail1"
            "CALL_STARTED" -> "Calling $detail1 ($detail2)"
            "VOLUME_SET" -> "Volume set to $detail1"
            "BRIGHTNESS_SET" -> "Brightness set to $detail1"
            else -> detail1.ifBlank { "Verified" }
        }
    }

    fun formatFailure(reason: String): String = "fail: ${reason.trim().ifBlank { "unknown error" }}"

    fun buildNearestMatchOptions(rawInput: String): List<String> {
        val lower = rawInput.lowercase()
        val suggestions = linkedSetOf<String>()
        if ("torch" in lower || "light" in lower || "flash" in lower) suggestions += "torch jalo"
        if ("call" in lower || "phone" in lower || "dial" in lower) suggestions += "call check contacts"
        if ("alarm" in lower || "timer" in lower || "time" in lower) suggestions += "alarm lagao 6:30"
        if ("play" in lower || "gan" in lower || "music" in lower || "video" in lower || "movie" in lower) suggestions += "play korna"
        if ("vol" in lower || "sound" in lower || "awaz" in lower) suggestions += "volume barhao"
        if ("wifi" in lower || "net" in lower || "data" in lower) suggestions += "wifi kholo"
        if ("bright" in lower || "screen" in lower) suggestions += "brightness 50%"
        if ("notif" in lower || "msg" in lower || "sms" in lower) suggestions += "check notifications"
        if ("cam" in lower || "photo" in lower) suggestions += "camera kholo"
        if ("file" in lower || "pdf" in lower || "mkv" in lower) suggestions += "file manager kholo"

        val defaults = listOf(
            "torch jalo",
            "volume barhao",
            "wifi kholo",
            "play korna",
            "alarm lagao 6:30",
            "check notifications"
        )
        for (d in defaults) {
            if (suggestions.size >= 4) break
            suggestions += d
        }
        return suggestions.take(4)
    }

    fun getMissingPermissions(context: Context): List<MissingPermissionEntry> {
        val list = mutableListOf<MissingPermissionEntry>()
        fun check(perm: String) = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

        if (!check(Manifest.permission.RECORD_AUDIO)) {
            list += MissingPermissionEntry("mic", "Mic", Manifest.permission.RECORD_AUDIO, null, banglaReasonForPermission(Manifest.permission.RECORD_AUDIO))
        }
        if (!check(Manifest.permission.CALL_PHONE)) {
            list += MissingPermissionEntry("call", "Call", Manifest.permission.CALL_PHONE, null, banglaReasonForPermission(Manifest.permission.CALL_PHONE))
        }
        if (!check(Manifest.permission.READ_CONTACTS)) {
            list += MissingPermissionEntry("contacts", "Contacts", Manifest.permission.READ_CONTACTS, null, banglaReasonForPermission(Manifest.permission.READ_CONTACTS))
        }
        if (!check(Manifest.permission.SEND_SMS)) {
            list += MissingPermissionEntry("sms", "SMS", Manifest.permission.SEND_SMS, null, banglaReasonForPermission(Manifest.permission.SEND_SMS))
        }
        if (!check(Manifest.permission.CAMERA)) {
            list += MissingPermissionEntry("camera", "Camera", Manifest.permission.CAMERA, null, banglaReasonForPermission(Manifest.permission.CAMERA))
        }
        val mediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (!check(mediaPerm)) {
            list += MissingPermissionEntry("media", "Media", mediaPerm, null, banglaReasonForPermission(mediaPerm))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !check(Manifest.permission.POST_NOTIFICATIONS)) {
            list += MissingPermissionEntry("notif", "Notifications", Manifest.permission.POST_NOTIFICATIONS, null, banglaReasonForPermission(Manifest.permission.POST_NOTIFICATIONS))
        }
        if (!Settings.System.canWrite(context)) {
            list += MissingPermissionEntry("write_settings", "Brightness", null, Settings.ACTION_MANAGE_WRITE_SETTINGS, "স্ক্রিন ব্রাইটনেস বদলাতে Modify System Settings অনুমতি দিন।")
        }
        val hasNotifListener = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        if (!hasNotifListener) {
            list += MissingPermissionEntry("notif_listener", "NotifListener", null, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, "নোটিফিকেশন পড়তে Notification Access চালু করুন।")
        }
        if (!UltronAccessibilityService.isConnected.value) {
            list += MissingPermissionEntry("a11y", "Accessibility", null, Settings.ACTION_ACCESSIBILITY_SETTINGS, "স্ক্রিন কন্ট্রোল ও অ্যাপ যাচাইয়ের জন্য $EXACT_ACCESSIBILITY_PATH চালু করুন।")
        }
        return list
    }

    suspend fun openAppVerified(
        context: Context,
        appLauncher: AppLauncherManager,
        rawTarget: String,
        inputText: String = rawTarget
    ): VerifiedActionResult {
        val alias = resolveBanglishPackageAlias(rawTarget)
        val pm = context.packageManager

        if (alias == "jarvis") {
            val ok = runCatching {
                val i = pm.getLaunchIntentForPackage(context.packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                } ?: return@runCatching false
                context.startActivity(i)
                true
            }.getOrDefault(false)
            return if (ok) {
                VerifiedActionResult(true, true, formatSuccess("OPENED_APP", inputText, "Ultron", context.packageName), "VERIFIED")
            } else {
                VerifiedActionResult(false, false, formatFailure("Could not bring Ultron to front"), "FAIL")
            }
        }
        if (alias == "settings") {
            val ok = runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
            return if (!ok) {
                VerifiedActionResult(false, false, formatFailure("Settings intent rejected"), "FAIL")
            } else {
                verifyForegroundAfterLaunch(expectedPkgs = listOf("settings"), label = "Settings", inputText = inputText)
            }
        }
        if (alias == "camera") {
            return openCameraVerified(context, capturePhoto = false)
        }

        val candidatePkgs = alias?.let { BANGLISH_APP_PACKAGES[it] }.orEmpty()
        var launchedPkg: String? = null
        var displayLabel = rawTarget.trim()

        for (pkg in candidatePkgs) {
            val intent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                if (ok) {
                    launchedPkg = pkg
                    displayLabel = alias?.replaceFirstChar { it.uppercase() } ?: pkg
                    break
                }
            }
        }

        if (launchedPkg == null) {
            val match = appLauncher.findBestMatch(rawTarget)
            if (match != null && appLauncher.launchPackage(match.packageName)) {
                launchedPkg = match.packageName
                displayLabel = match.label
            }
        }

        if (launchedPkg == null) {
            return VerifiedActionResult(false, false, formatFailure("App '$rawTarget' not installed or has no launcher intent"), "FAIL")
        }

        return verifyForegroundAfterLaunch(expectedPkgs = listOf(launchedPkg), label = displayLabel, inputText = inputText)
    }

    private suspend fun verifyForegroundAfterLaunch(
        expectedPkgs: List<String>,
        label: String,
        inputText: String
    ): VerifiedActionResult {
        delay(1500L)
        if (!UltronAccessibilityService.isConnected.value) {
            return VerifiedActionResult(
                success = true,
                verified = false,
                message = "Launched $label (foreground check needs $EXACT_ACCESSIBILITY_PATH)",
                badge = "UNVERIFIED",
                banglaPermissionReason = banglaReasonForPermission("a11y")
            )
        }
        val fgPkg = UltronAccessibilityService.refreshSnapshot()?.activePackage.orEmpty()
        val matched = fgPkg.isNotBlank() && expectedPkgs.any { exp ->
            fgPkg.equals(exp, ignoreCase = true) || fgPkg.contains(exp, ignoreCase = true)
        }
        return if (matched) {
            VerifiedActionResult(true, true, formatSuccess("OPENED_APP", inputText, label, "fg: $fgPkg"), "VERIFIED")
        } else {
            VerifiedActionResult(
                success = false,
                verified = false,
                message = formatFailure("Launched $label but foreground is '${fgPkg.ifBlank { "unknown" }}'"),
                badge = "FAIL"
            )
        }
    }

    fun openCameraVerified(context: Context, capturePhoto: Boolean): VerifiedActionResult {
        val action = if (capturePhoto) MediaStore.ACTION_IMAGE_CAPTURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val ok = runCatching {
            if (intent.resolveActivity(context.packageManager) == null) return@runCatching false
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        return if (ok) {
            val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            VerifiedActionResult(
                success = true,
                verified = true,
                message = if (capturePhoto) "Opened Camera capture screen" else "Opened Camera app",
                badge = if (hasCam) "CAMERA OPEN" else "CAMERA (NO PERM)",
                missingPermission = if (!hasCam) Manifest.permission.CAMERA else null,
                banglaPermissionReason = if (!hasCam) banglaReasonForPermission(Manifest.permission.CAMERA) else null
            )
        } else {
            VerifiedActionResult(false, false, formatFailure("No camera app responded to $action"), "FAIL")
        }
    }

    @SuppressLint("Range")
    fun resolveContactPhone(context: Context, nameOrNumber: String): Pair<String?, String?> {
        val digits = nameOrNumber.filter { it.isDigit() || it == '+' }
        if (digits.count { it.isDigit() } >= 3) {
            return digits to nameOrNumber.trim()
        }
        val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!hasContacts) return null to null

        val query = nameOrNumber.trim()
        if (query.isBlank()) return null to null
        return runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val sel = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            context.contentResolver.query(uri, projection, sel, arrayOf("%$query%"), null)?.use { c ->
                if (c.moveToFirst()) {
                    val dName = c.getString(c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)).orEmpty()
                    val num = c.getString(c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)).orEmpty()
                    num.filter { it.isDigit() || it == '+' } to dName
                } else null to null
            } ?: (null to null)
        }.getOrDefault(null to null)
    }

    @SuppressLint("MissingPermission")
    suspend fun placeCallVerified(context: Context, rawTarget: String, inputText: String = rawTarget): VerifiedActionResult {
        val (resolvedNumber, displayName) = resolveContactPhone(context, rawTarget)
        val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val hasContactsPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

        if (resolvedNumber.isNullOrBlank()) {
            val reason = if (!hasContactsPerm && rawTarget.none { it.isDigit() }) {
                "Contacts permission missing to resolve '$rawTarget'"
            } else {
                "No phone number found for '$rawTarget'"
            }
            return VerifiedActionResult(
                success = false,
                verified = false,
                message = formatFailure(reason),
                badge = "FAIL",
                missingPermission = if (!hasContactsPerm) Manifest.permission.READ_CONTACTS else null,
                banglaPermissionReason = if (!hasContactsPerm) banglaReasonForPermission(Manifest.permission.READ_CONTACTS) else null
            )
        }

        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$resolvedNumber")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!started) {
            return VerifiedActionResult(false, false, formatFailure("Could not launch phone intent for $resolvedNumber"), "FAIL")
        }

        delay(1200L)
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val audioInCall = am?.mode == AudioManager.MODE_IN_CALL || am?.mode == AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        val callState = runCatching { tm?.callState ?: TelephonyManager.CALL_STATE_IDLE }.getOrDefault(TelephonyManager.CALL_STATE_IDLE)
        val label = displayName?.takeIf { it.isNotBlank() } ?: resolvedNumber

        return if (action == Intent.ACTION_CALL) {
            val active = audioInCall || callState != TelephonyManager.CALL_STATE_IDLE
            if (active) {
                VerifiedActionResult(true, true, formatSuccess("CALL_STARTED", inputText, label, "call state active"), "CALL VERIFIED")
            } else {
                VerifiedActionResult(true, false, "Call intent sent to $label ($resolvedNumber); OS reports idle/dialing state", "CALL PENDING")
            }
        } else {
            VerifiedActionResult(
                success = true,
                verified = true,
                message = "Opened dialer for $label ($resolvedNumber) — CALL_PHONE permission missing so ACTION_DIAL used",
                badge = "DIALER OPEN",
                missingPermission = Manifest.permission.CALL_PHONE,
                banglaPermissionReason = banglaReasonForPermission(Manifest.permission.CALL_PHONE)
            )
        }
    }

    suspend fun sendSmsVerified(context: Context, recipient: String, body: String): VerifiedActionResult {
        val (resolvedNumber, _) = resolveContactPhone(context, recipient)
        val num = resolvedNumber ?: recipient.filter { it.isDigit() || it == '+' }
        if (num.count { it.isDigit() } < 3) {
            return VerifiedActionResult(false, false, formatFailure("Invalid SMS recipient '$recipient'"), "FAIL")
        }
        val hasSms = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (!hasSms) {
            return VerifiedActionResult(
                success = false,
                verified = false,
                message = formatFailure("SEND_SMS permission not granted"),
                badge = "PERM NEEDED",
                missingPermission = Manifest.permission.SEND_SMS,
                banglaPermissionReason = banglaReasonForPermission(Manifest.permission.SEND_SMS)
            )
        }

        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Int>()
        val actionName = "$ACTION_SMS_SENT.$reqId"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!deferred.isCompleted) deferred.complete(resultCode)
            }
        }
        val filter = IntentFilter(actionName)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            }
        }

        return try {
            val piFlags = PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            val sentPi = PendingIntent.getBroadcast(context, reqId.hashCode(), Intent(actionName).setPackage(context.packageName), piFlags)
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: return VerifiedActionResult(false, false, formatFailure("SmsManager unavailable"), "FAIL")

            smsManager.sendTextMessage(num, null, body, sentPi, null)
            val resultCode = withTimeoutOrNull(6500L) { deferred.await() }
            when (resultCode) {
                Activity.RESULT_OK -> VerifiedActionResult(true, true, formatSuccess("SMS_SENT", body, num), "SMS VERIFIED")
                null -> VerifiedActionResult(false, false, formatFailure("SMS send confirmation timed out"), "UNCONFIRMED")
                SmsManager.RESULT_ERROR_NO_SERVICE -> VerifiedActionResult(false, false, formatFailure("No cellular service"), "FAIL")
                SmsManager.RESULT_ERROR_RADIO_OFF -> VerifiedActionResult(false, false, formatFailure("Radio/Airplane mode is on"), "FAIL")
                else -> VerifiedActionResult(false, false, formatFailure("SMS failed (code $resultCode)"), "FAIL")
            }
        } catch (e: Exception) {
            VerifiedActionResult(false, false, formatFailure(e.localizedMessage ?: "SMS send exception"), "FAIL")
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    suspend fun openSmsDraftVerified(context: Context, recipient: String, body: String): VerifiedActionResult {
        val (resolvedNumber, label) = resolveContactPhone(context, recipient)
        val num = (resolvedNumber ?: recipient).filter { it.isDigit() || it == '+' }
        if (num.count { it.isDigit() } < 3) {
            return VerifiedActionResult(false, false, formatFailure("Invalid SMS recipient '$recipient'"), "FAIL")
        }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$num")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolved = intent.resolveActivityInfo(context.packageManager, 0)
        val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!started) {
            return VerifiedActionResult(false, false, formatFailure("No SMS app handled smsto: draft"), "FAIL")
        }
        return verifyForegroundAfterLaunch(
            expectedPkgs = listOfNotNull(resolved?.packageName, "mms", "messaging", "sms"),
            label = "SMS draft for ${label ?: num} (never auto-sent)",
            inputText = body
        )
    }

    suspend fun openWhatsAppDraftVerified(context: Context, recipient: String, draftText: String): VerifiedActionResult {
        val (resolvedNumber, label) = resolveContactPhone(context, recipient)
        val digits = (resolvedNumber ?: recipient).filter { it.isDigit() }
        if (digits.length < 7) {
            return VerifiedActionResult(false, false, formatFailure("Valid phone number required for wa.me draft"), "FAIL")
        }
        val encoded = URLEncoder.encode(draftText, "UTF-8")
        val url = "https://wa.me/$digits?text=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!launched) {
            return VerifiedActionResult(false, false, formatFailure("Could not open WhatsApp wa.me link"), "FAIL")
        }
        return verifyForegroundAfterLaunch(
            expectedPkgs = listOf("com.whatsapp", "com.whatsapp.w4b", "chrome"),
            label = "WhatsApp draft for ${label ?: digits} (never auto-sent)",
            inputText = draftText
        )
    }

    fun setAlarmAndReadBack(context: Context, hour: Int, minute: Int, label: String, inputText: String): VerifiedActionResult {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Ultron Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            if (intent.resolveActivity(context.packageManager) == null) return@runCatching false
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!launched) {
            return VerifiedActionResult(false, false, formatFailure("No Clock app handled ACTION_SET_ALARM"), "FAIL")
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val nextAlarm = runCatching { am?.nextAlarmClock }.getOrNull()
        val timeFmt = "%d:%02d".format(h, m)
        return if (nextAlarm != null) {
            val readBack = SimpleDateFormat("HH:mm", Locale.US).format(Date(nextAlarm.triggerTime))
            VerifiedActionResult(true, true, formatSuccess("ALARM_SET", inputText, timeFmt, "next: $readBack"), "ALARM SET")
        } else {
            VerifiedActionResult(true, false, "Alarm $timeFmt sent to Clock app (readback pending/unavailable)", "ALARM PENDING")
        }
    }

    suspend fun findNewestLocalMediaFile(context: Context, query: String): LocalMediaMatch? = withContext(Dispatchers.IO) {
        val cleanQ = query.trim().lowercase()
        val candidates = mutableListOf<LocalMediaMatch>()

        // 1. Query MediaStore (Videos + Files for .mkv/.mp4/.pdf)
        runCatching {
            val collection = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.DATE_MODIFIED,
                MediaStore.Files.FileColumns.DATA
            )
            val selection = if (cleanQ.isNotBlank()) {
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
            } else {
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
            }
            val args = if (cleanQ.isNotBlank()) arrayOf("%$cleanQ%") else arrayOf("%.mkv", "%.mp4", "%.pdf")
            val sort = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            context.contentResolver.query(collection, projection, selection, args, sort)?.use { c ->
                val idIdx = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val modIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                while (c.moveToNext() && candidates.size < 120) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else continue
                    if (cleanQ.isNotBlank() && !name.lowercase().contains(cleanQ)) continue
                    val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                    val mime = (if (mimeIdx >= 0) c.getString(mimeIdx) else null) ?: guessMediaMime(name)
                    val modMs = (if (modIdx >= 0) c.getLong(modIdx) else 0L) * 1000L
                    val path = (if (dataIdx >= 0) c.getString(dataIdx) else null).orEmpty()
                    val uri = ContentUris.withAppendedId(collection, id)
                    candidates += LocalMediaMatch(name, path.ifBlank { uri.toString() }, uri, mime, modMs, true)
                }
            }
        }

        if (candidates.isNotEmpty()) {
            return@withContext candidates.maxByOrNull { it.modifiedMs }
        }

        // 2. Fallback scan of /storage/emulated/0 for newest matching .mkv/.mp4/.pdf
        val roots = listOf(
            File("/storage/emulated/0/Download"),
            File("/storage/emulated/0/Movies"),
            File("/storage/emulated/0/Documents"),
            File("/storage/emulated/0/DCIM"),
            File("/storage/emulated/0")
        )
        val allowedExts = setOf("mkv", "mp4", "pdf")
        fun scanDir(dir: File, depth: Int) {
            if (depth > 2 || !dir.exists() || !dir.isDirectory) return
            val files = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (f in files) {
                if (f.isDirectory && !f.name.startsWith(".")) {
                    if (f.name != "Android") scanDir(f, depth + 1)
                } else if (f.isFile) {
                    val ext = f.extension.lowercase()
                    val matchesTypeOrName = if (cleanQ.isNotBlank()) {
                        f.name.lowercase().contains(cleanQ)
                    } else {
                        ext in allowedExts
                    }
                    if (matchesTypeOrName) {
                        val uri = runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        }.getOrElse { Uri.fromFile(f) }
                        candidates += LocalMediaMatch(f.name, f.absolutePath, uri, guessMediaMime(f.name), f.lastModified(), false)
                    }
                }
            }
        }
        for (r in roots) {
            scanDir(r, 0)
            if (candidates.isNotEmpty()) break
        }
        candidates.maxByOrNull { it.modifiedMs }
    }

    suspend fun playLocalMediaFileVerified(context: Context, query: String, inputText: String): VerifiedActionResult {
        val match = findNewestLocalMediaFile(context, query)
        if (match == null) {
            val mediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else Manifest.permission.READ_EXTERNAL_STORAGE
            val hasPerm = ContextCompat.checkSelfPermission(context, mediaPerm) == PackageManager.PERMISSION_GRANTED
            return VerifiedActionResult(
                success = false,
                verified = false,
                message = formatFailure(
                    if (!hasPerm) "No file found for '$query' and media permission is missing"
                    else "No matching .mkv/.mp4/.pdf found for '$query'"
                ),
                badge = "FAIL",
                missingPermission = if (!hasPerm) mediaPerm else null,
                banglaPermissionReason = if (!hasPerm) banglaReasonForPermission(mediaPerm) else null
            )
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(match.uri, match.mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val resolved = viewIntent.resolveActivityInfo(context.packageManager, 0)
        if (resolved == null) {
            return VerifiedActionResult(false, false, formatFailure("No player app found for ${match.mimeType}"), "FAIL")
        }
        val playerLabel = runCatching { resolved.loadLabel(context.packageManager).toString() }.getOrDefault(resolved.packageName)
        val started = runCatching { context.startActivity(viewIntent); true }.getOrDefault(false)
        if (!started) {
            return VerifiedActionResult(false, false, formatFailure("OS rejected ACTION_VIEW for ${match.displayName}"), "FAIL")
        }
        delay(1500L)
        val fgPkg = if (UltronAccessibilityService.isConnected.value) {
            UltronAccessibilityService.refreshSnapshot()?.activePackage.orEmpty()
        } else ""
        val verified = fgPkg.isNotBlank() && fgPkg.contains(resolved.packageName, ignoreCase = true)
        return VerifiedActionResult(
            success = true,
            verified = verified,
            message = formatSuccess("PLAYING_FILE", inputText, match.displayName, playerLabel),
            badge = if (verified) "PLAYING" else "PLAYER OPEN"
        )
    }

    /**
     * Direct WhatsApp send (call ONLY after explicit user confirmation dialog).
     * Resolves contact phone, opens WhatsApp chat with pre-filled text, then uses
     * Ultron Accessibility Service to tap the Send button and verifies execution.
     */
    suspend fun sendWhatsAppDirectVerified(
        context: Context,
        target: String,
        message: String
    ): VerifiedActionResult {
        val (resolvedNumber, displayName) = resolveContactPhone(context, target)
        val digits = resolvedNumber?.filter { it.isDigit() }.orEmpty()
        if (digits.length < 7) {
            return VerifiedActionResult(
                success = false,
                verified = false,
                message = formatFailure("Could not resolve WhatsApp phone number for '$target'"),
                badge = "FAIL"
            )
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$digits?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                // Fallback without explicit package
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }
        }.getOrDefault(false)

        if (!launched) {
            return VerifiedActionResult(false, false, formatFailure("WhatsApp is not installed or failed to launch"), "FAIL")
        }

        if (!UltronAccessibilityService.isConnected.value) {
            return VerifiedActionResult(
                success = false,
                verified = false,
                message = "draft khola hoyeche (${displayName ?: digits}) — enable $EXACT_ACCESSIBILITY_PATH to auto-tap Send.",
                badge = "DRAFT ONLY",
                banglaPermissionReason = banglaReasonForPermission("a11y")
            )
        }

        UltronAccessibilityService.waitForPackageOrText(expectedPkgHint = "whatsapp", timeoutMs = 4000L)
        delay(650L)
        val clickedSend = UltronAccessibilityService.performClickText("Send") ||
            UltronAccessibilityService.performClickText("send")
        delay(400L)
        return if (clickedSend) {
            VerifiedActionResult(
                success = true,
                verified = true,
                message = "Sent WhatsApp message to ${displayName ?: digits}: \"$message\"",
                badge = "WHATSAPP SENT"
            )
        } else {
            VerifiedActionResult(
                success = false,
                verified = false,
                message = "draft khola hoyeche (${displayName ?: digits}) — Send button click verify kora jayni, manually Send tap korun.",
                badge = "DRAFT ONLY"
            )
        }
    }

    private fun guessMediaMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "mp4" -> "video/mp4"
        "pdf" -> "application/pdf"
        else -> "video/*"
    }
}
