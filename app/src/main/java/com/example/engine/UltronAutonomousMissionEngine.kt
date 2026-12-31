package com.example.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.NotificationLogDao
import com.example.data.local.NotificationLogEntity
import com.example.data.local.TaskLogDao
import com.example.data.local.TaskLogEntity
import com.example.service.ScreenSnapshot
import com.example.service.UltronAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class MissionPhase(val label: String) {
    UNDERSTAND("UNDERSTAND"),
    ANALYSE("ANALYSE"),
    PLAN("PLAN"),
    EXECUTE("EXECUTE"),
    VERIFY("VERIFY"),
    REPORT("REPORT"),
    NEEDS_APPROVAL("AWAITING APPROVAL"),
    STOPPED("STOPPED"),
    FAILED("FAILED")
}

data class AutonomousMissionStep(
    val order: Int,
    val phase: MissionPhase,
    val title: String,
    val detail: String,
    val status: String // "PENDING" | "RUNNING" | "SUCCESS" | "SKIPPED" | "BLOCKED" | "FAILED"
)

data class AutonomousMissionSnapshot(
    val missionId: String = "",
    val goal: String = "",
    val phase: MissionPhase = MissionPhase.REPORT,
    val isRunning: Boolean = false,
    val steps: List<AutonomousMissionStep> = emptyList(),
    val summary: String = "",
    val preparedDraftText: String = "",
    val updatedAtMs: Long = 0L
)

data class ScreenIntelligenceReport(
    val activePackage: String,
    val windowTitle: String,
    val isSensitiveFinancialScreen: Boolean,
    val sensitiveReason: String?,
    val hasPopupDialog: Boolean,
    val safeDismissCandidate: String?,
    val hasErrorBanner: Boolean,
    val errorText: String,
    val isLoading: Boolean,
    val interactiveMap: String,
    val elementCount: Int
)

data class SpamAuditResult(
    val totalScanned: Int,
    val spamItems: List<NotificationLogEntity>,
    val highRiskItems: List<Pair<NotificationLogEntity, String>>,
    val importantItems: List<NotificationLogEntity>,
    val reportText: String
)

data class OrganizeDownloadsResult(
    val movedCount: Int,
    val skippedCount: Int,
    val categoryCounts: Map<String, Int>,
    val safNote: String,
    val reportText: String
)

data class VideoUploadPrepResult(
    val success: Boolean,
    val videoItem: ManagedFileItem?,
    val targetApp: String,
    val title: String,
    val caption: String,
    val hashtags: String,
    val clipboardCopied: Boolean,
    val shareSheetLaunched: Boolean,
    val reportText: String
)

data class ScreenAgentDecision(
    val action: String, // CLICK_TEXT | TYPE_TEXT | SCROLL_DOWN | SCROLL_UP | BACK | WAIT | DONE | NEEDS_USER | ABORT
    val target: String,
    val reason: String
)

/**
 * Real-time Screen Intelligence analyzer working on live AccessibilityService ScreenSnapshot data.
 * Builds a numbered interactive map for AI decision-making and enforces financial/security guards.
 */
object UltronScreenIntelligence {
    private val financialPackages = listOf(
        "gpay", "paisa", "phonepe", "paytm", "bhim", "paypal", "stripe",
        "sbi", "hdfc", "icici", "axis", "kotak", "binance", "coinbase", "bank"
    )
    private val financialPhrases = listOf(
        "enter upi pin", "confirm payment", "pay now", "place order", "complete purchase",
        "card number", "cvv", "expiry date", "bank transfer", "send money", "debit card",
        "credit card", "net banking", "authorize payment", "enter mpin", "checkout"
    )
    private val safeDismissLabels = listOf(
        "not now", "maybe later", "skip", "dismiss", "close", "no thanks", "later", "got it"
    )
    private val popupHints = listOf(
        "allow ", "turn on notifications", "rate us", "update available",
        "cookie", "accept all", "not now", "maybe later", "subscribe", "enable location"
    )

    fun analyze(snapshot: ScreenSnapshot?): ScreenIntelligenceReport {
        if (snapshot == null) {
            return ScreenIntelligenceReport(
                activePackage = "",
                windowTitle = "",
                isSensitiveFinancialScreen = false,
                sensitiveReason = null,
                hasPopupDialog = false,
                safeDismissCandidate = null,
                hasErrorBanner = false,
                errorText = "",
                isLoading = false,
                interactiveMap = "(No active screen snapshot available)",
                elementCount = 0
            )
        }

        val pkgLower = snapshot.activePackage.lowercase()
        val fullTextLower = (snapshot.windowTitle + " " + snapshot.visibleTextSummary).lowercase()

        val matchedFinPkg = financialPackages.firstOrNull { it in pkgLower }
        val matchedFinPhrase = financialPhrases.firstOrNull { it in fullTextLower }
        val isFinancial = matchedFinPhrase != null || (matchedFinPkg != null && ("pay" in fullTextLower || "pin" in fullTextLower || "amount" in fullTextLower || "send" in fullTextLower))
        val sensitiveReason = when {
            matchedFinPhrase != null -> "Payment/financial screen detected (\"$matchedFinPhrase\")."
            isFinancial && matchedFinPkg != null -> "Financial app ($matchedFinPkg) transaction screen detected."
            else -> null
        }

        val hasPopup = popupHints.any { it in fullTextLower }
        val dismissLabel = snapshot.elements
            .firstOrNull { el ->
                el.clickable && safeDismissLabels.any { lbl ->
                    el.text.equals(lbl, ignoreCase = true) || el.hint.equals(lbl, ignoreCase = true)
                }
            }
            ?.text

        val lines = snapshot.elements.take(32).mapIndexed { idx, el ->
            val label = el.text.ifBlank { el.hint }.ifBlank { el.resourceId }.take(60)
            val flags = buildList {
                if (el.clickable) add("clickable")
                if (el.editable) add("editable")
                if (el.scrollable) add("scrollable")
                if (el.isCheckable) add(if (el.isChecked) "checked" else "unchecked")
            }.joinToString(",")
            "[$idx] ${el.className} \"$label\" @(${el.centerX.toInt()},${el.centerY.toInt()}) ${if (flags.isNotBlank()) "[$flags]" else ""}"
        }

        return ScreenIntelligenceReport(
            activePackage = snapshot.activePackage,
            windowTitle = snapshot.windowTitle,
            isSensitiveFinancialScreen = isFinancial,
            sensitiveReason = sensitiveReason,
            hasPopupDialog = hasPopup || dismissLabel != null,
            safeDismissCandidate = dismissLabel,
            hasErrorBanner = snapshot.detectedErrorText.isNotBlank(),
            errorText = snapshot.detectedErrorText,
            isLoading = snapshot.hasLoadingIndicator,
            interactiveMap = if (lines.isEmpty()) "(No readable interactive elements)" else lines.joinToString("\n"),
            elementCount = snapshot.elements.size
        )
    }

    fun hasScreenChanged(before: ScreenSnapshot?, after: ScreenSnapshot?): Boolean {
        if (before == null && after == null) return false
        if (before == null || after == null) return true
        return before.activePackage != after.activePackage ||
            before.visibleTextSummary != after.visibleTextSummary ||
            before.elements.count { it.isChecked } != after.elements.count { it.isChecked } ||
            before.elements.size != after.elements.size
    }

    fun parseDecision(raw: String): ScreenAgentDecision {
        val actionMatch = Regex("ACTION:\\s*([A-Z_]+)", RegexOption.IGNORE_CASE).find(raw)
        val targetMatch = Regex("TARGET:\\s*(.+)", RegexOption.IGNORE_CASE).find(raw)
        val reasonMatch = Regex("REASON:\\s*(.+)", RegexOption.IGNORE_CASE).find(raw)
        val action = actionMatch?.groupValues?.get(1)?.uppercase()?.trim() ?: "ABORT"
        val target = targetMatch?.groupValues?.get(1)?.trim()?.removeSurrounding("\"") ?: ""
        val reason = reasonMatch?.groupValues?.get(1)?.trim() ?: raw.take(140)
        return ScreenAgentDecision(action = action, target = target, reason = reason)
    }
}

/**
 * Closed-loop Autonomous Mission Engine implementing:
 * Understand → Analyse → Plan → Execute → Verify → Report.
 * Every operation uses genuine Android APIs, FileManagerEngine, Room NotificationLogDao,
 * AccessibilityService automation, and explicit security/approval gates.
 */
object UltronAutonomousMissionEngine {

    private val emergencyStopPhrases = listOf(
        "ultron stop", "stop ultron", "emergency stop", "stop everything",
        "abort mission", "abort task", "ultron abort", "kill all tasks",
        "thamo ultron", "ultron thamo", "ruko ultron", "ultron ruko",
        "সাবধান থামো", "আলট্রন থামো", "अल्ट्रॉन रुको"
    )

    fun isEmergencyStopCommand(raw: String): Boolean {
        val clean = raw.trim().lowercase().replace(Regex("[.!?,]+"), "")
        if (clean.isBlank()) return false
        return clean == "stop" ||
            clean == "abort" ||
            emergencyStopPhrases.any { phrase -> clean == phrase || clean.startsWith("$phrase ") || clean.endsWith(" $phrase") }
    }

    fun classifyFileFolder(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pdf", "doc", "docx", "txt", "md", "csv", "xls", "xlsx", "ppt", "pptx", "json", "xml", "rtf" -> "Documents"
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "svg" -> "Images"
            "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v" -> "Videos"
            "mp3", "wav", "aac", "m4a", "ogg", "flac", "opus" -> "Audio"
            "zip", "rar", "7z", "tar", "gz", "apk" -> "Archives"
            else -> "Other"
        }
    }

    suspend fun executeOrganizeDownloads(
        vaultDir: File,
        safRootLinked: Boolean,
        taskLogDao: TaskLogDao? = null,
        onMissionUpdate: (AutonomousMissionSnapshot) -> Unit = {}
    ): OrganizeDownloadsResult = withContext(Dispatchers.IO) {
        val missionId = "org_${UUID.randomUUID().toString().take(8)}"
        val steps = mutableListOf(
            AutonomousMissionStep(1, MissionPhase.ANALYSE, "Scan Vault root", "Inspect unorganized files", "RUNNING"),
            AutonomousMissionStep(2, MissionPhase.EXECUTE, "Sort into category folders", "Documents, Images, Videos, Audio, Archives", "PENDING"),
            AutonomousMissionStep(3, MissionPhase.VERIFY, "Verify moved files", "Confirm zero deletions", "PENDING")
        )
        fun publish(phase: MissionPhase, running: Boolean, summary: String) {
            onMissionUpdate(AutonomousMissionSnapshot(missionId, "Organize Downloads / Vault", phase, running, steps.toList(), summary, updatedAtMs = System.currentTimeMillis()))
        }
        publish(MissionPhase.ANALYSE, true, "Scanning Vault files...")

        if (!vaultDir.exists()) vaultDir.mkdirs()
        val looseFiles = vaultDir.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }.orEmpty()
        steps[0] = steps[0].copy(status = "SUCCESS", detail = "Found ${looseFiles.size} unorganized file(s) in Vault root")

        if (looseFiles.isEmpty()) {
            val safNote = if (safRootLinked) {
                "Android SAF folders require per-folder move permission; external files were left untouched safely."
            } else {
                "Grant a Downloads folder in File Manager if you also want ULTRON to scan external downloads."
            }
            steps[1] = steps[1].copy(status = "SKIPPED", detail = "Already organized")
            steps[2] = steps[2].copy(status = "SUCCESS", detail = "No files moved or deleted")
            val msg = "ULTRON Vault root is already clean (0 loose files to sort). $safNote"
            publish(MissionPhase.REPORT, false, msg)
            return@withContext OrganizeDownloadsResult(0, 0, emptyMap(), safNote, msg)
        }

        steps[1] = steps[1].copy(status = "RUNNING")
        publish(MissionPhase.EXECUTE, true, "Sorting ${looseFiles.size} files into folders...")

        var moved = 0
        var skipped = 0
        val counts = linkedMapOf<String, Int>()
        for (file in looseFiles) {
            val folderName = classifyFileFolder(file.name)
            val targetDir = File(vaultDir, folderName).apply { mkdirs() }
            var dest = File(targetDir, file.name)
            if (dest.exists()) {
                val base = file.name.substringBeforeLast('.')
                val ext = if (file.name.contains('.')) ".${file.name.substringAfterLast('.')}" else ""
                dest = File(targetDir, "${base}_${System.currentTimeMillis() % 10000}$ext")
            }
            val ok = runCatching {
                file.renameTo(dest) || (file.copyTo(dest, overwrite = false).length() == file.length() && file.delete())
            }.getOrDefault(false)
            if (ok && dest.exists()) {
                moved++
                counts[folderName] = (counts[folderName] ?: 0) + 1
            } else {
                skipped++
            }
        }

        steps[1] = steps[1].copy(status = if (moved > 0) "SUCCESS" else "FAILED", detail = "Moved $moved, skipped $skipped")
        steps[2] = steps[2].copy(status = "SUCCESS", detail = "Verified destination folders; 0 files deleted")

        val safNote = if (safRootLinked) {
            "External SAF downloads were left intact safely to respect Android scoped-storage rules."
        } else {
            "Tip: Import or share Downloads into ULTRON Vault for 1-tap automatic organization."
        }
        val breakdown = counts.entries.joinToString(", ") { "${it.key}: ${it.value}" }
        val report = "Organized $moved file(s) safely ($breakdown)${if (skipped > 0) ", skipped $skipped" else ""}. Nothing was deleted. $safNote"

        runCatching {
            taskLogDao?.insert(
                TaskLogEntity(
                    planId = missionId,
                    stepOrder = 1,
                    agentName = "File Intelligence Engine",
                    title = "Organize Vault Downloads",
                    actionType = "ORGANIZE_FILES",
                    status = if (moved > 0) "SUCCESS" else "FAILED",
                    resultMessage = report
                )
            )
        }
        publish(MissionPhase.REPORT, false, report)
        OrganizeDownloadsResult(moved, skipped, counts, safNote, report)
    }

    suspend fun executeSpamAudit(
        notificationDao: NotificationLogDao,
        onMissionUpdate: (AutonomousMissionSnapshot) -> Unit = {}
    ): SpamAuditResult = withContext(Dispatchers.IO) {
        val missionId = "spam_${UUID.randomUUID().toString().take(8)}"
        val recent = runCatching { notificationDao.getRecentSnapshot() }.getOrDefault(emptyList())
        val spam = mutableListOf<NotificationLogEntity>()
        val highRisk = mutableListOf<Pair<NotificationLogEntity, String>>()
        val important = mutableListOf<NotificationLogEntity>()

        for (n in recent) {
            val risk = JarvisTools.analyzeNotificationRisk(n.sender, n.message)
            val (category, priority) = JarvisTools.classifyNotification(n.packageName, n.sender, n.message)
            when {
                n.isSensitiveOtp -> important += n
                risk != null -> highRisk += n to risk
                category == "OTP_FINANCE" || category == "CALL_ALERT" || priority >= 3 -> important += n
                n.category == "PROMO_SPAM" || category == "PROMO_SPAM" -> spam += n
                else -> important += n
            }
        }

        val report = buildString {
            append("Scanned ${recent.size} stored notification(s): ")
            if (recent.isEmpty()) {
                append("No captured notifications yet. Enable Notification Access in Setup Wizard to audit incoming spam and alerts.")
            } else {
                append("${highRisk.size} phishing/scam warning(s), ${spam.size} promo/spam alert(s) safe to clear, and ${important.size} important/OTP item(s) protected.")
                if (highRisk.isNotEmpty()) {
                    append("\nHigh risk: ")
                    append(highRisk.take(3).joinToString("; ") { "${it.first.appLabel}: \"${it.first.sender.take(40)}\"" })
                }
                if (spam.isNotEmpty()) {
                    append("\nSafe-to-clear promos: ")
                    append(spam.take(4).joinToString("; ") { "${it.appLabel}: \"${it.sender.take(36)}\"" })
                }
                append("\nNo messages were deleted automatically — review in Notifications before clearing.")
            }
        }

        val steps = listOf(
            AutonomousMissionStep(1, MissionPhase.ANALYSE, "Read notification log", "${recent.size} entries inspected", "SUCCESS"),
            AutonomousMissionStep(2, MissionPhase.VERIFY, "Classify spam vs OTP/important", "${spam.size} spam • ${highRisk.size} high-risk", "SUCCESS"),
            AutonomousMissionStep(3, MissionPhase.REPORT, "Protected important alerts", "${important.size} preserved untouched", "SUCCESS")
        )
        onMissionUpdate(AutonomousMissionSnapshot(missionId, "Spam & Risk Notification Audit", MissionPhase.NEEDS_APPROVAL, false, steps, report, updatedAtMs = System.currentTimeMillis()))
        SpamAuditResult(recent.size, spam, highRisk, important, report)
    }

    suspend fun executePrepareVideoUpload(
        context: Context,
        fileManager: FileManagerEngine,
        safGrantedTreeUris: List<Uri>,
        targetAppName: String,
        videoQuery: String,
        generateCaptionAndTags: suspend (fileName: String, sizeLabel: String, targetApp: String) -> Triple<String, String, String>,
        onMissionUpdate: (AutonomousMissionSnapshot) -> Unit = {}
    ): VideoUploadPrepResult {
        val missionId = "vid_${UUID.randomUUID().toString().take(8)}"
        val appLabel = targetAppName.trim().ifBlank { "Instagram" }
        val steps = mutableListOf(
            AutonomousMissionStep(1, MissionPhase.ANALYSE, "Locate video file", "Scanning Vault & SAF", "RUNNING"),
            AutonomousMissionStep(2, MissionPhase.PLAN, "Generate title, caption & hashtags", "Tailored for $appLabel", "PENDING"),
            AutonomousMissionStep(3, MissionPhase.EXECUTE, "Copy caption & open $appLabel share sheet", "Stops before publishing", "PENDING")
        )
        fun publish(phase: MissionPhase, running: Boolean, summary: String, draft: String = "") {
            onMissionUpdate(AutonomousMissionSnapshot(missionId, "Prepare $appLabel Video Upload", phase, running, steps.toList(), summary, preparedDraftText = draft, updatedAtMs = System.currentTimeMillis()))
        }
        publish(MissionPhase.ANALYSE, true, "Locating video for $appLabel...")

        val matched = withContext(Dispatchers.IO) {
            val vaultVideos = fileManager.listVaultFiles().filter { it.category == "VIDEO" }
            val safVideos = safGrantedTreeUris.flatMap { fileManager.listSafTreeFiles(it) }.filter { it.category == "VIDEO" }
            FileManagerEngine.findNewestMatchingFile(vaultVideos + safVideos, videoQuery, "VIDEO")
        }

        if (matched == null) {
            steps[0] = steps[0].copy(status = "FAILED", detail = "No matching video found")
            val msg = "No matching video found in ULTRON Vault or granted SAF folders. Import or grant access to your video folder in File Manager first."
            publish(MissionPhase.FAILED, false, msg)
            return VideoUploadPrepResult(false, null, appLabel, "", "", "", false, false, msg)
        }

        val sizeLabel = FileManagerEngine.formatBytes(matched.sizeBytes)
        steps[0] = steps[0].copy(status = "SUCCESS", detail = "Selected ${matched.name} ($sizeLabel)")
        steps[1] = steps[1].copy(status = "RUNNING")
        publish(MissionPhase.PLAN, true, "Generating title, caption & hashtags...")

        val (title, caption, hashtags) = runCatching {
            generateCaptionAndTags(matched.name, sizeLabel, appLabel)
        }.getOrElse {
            val cleanBase = matched.name.substringBeforeLast('.').replace(Regex("[_-]+"), " ").trim().ifBlank { "New Video" }
            Triple(cleanBase, "Check out $cleanBase — prepared via ULTRON.", "#ultron #video #reels #trending")
        }
        val fullDraft = buildString {
            if (title.isNotBlank()) appendLine(title)
            if (caption.isNotBlank()) appendLine(caption)
            if (hashtags.isNotBlank()) append(hashtags)
        }.trim()
        steps[1] = steps[1].copy(status = "SUCCESS", detail = "Prepared draft (${fullDraft.length} chars)")

        steps[2] = steps[2].copy(status = "RUNNING")
        val copied = runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("ULTRON Upload Caption", fullDraft))
            cm != null
        }.getOrDefault(false)

        val shareUri = runCatching {
            if (matched.isInVault) {
                val file = File(Uri.parse(matched.uriString).path ?: "")
                if (file.exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } else Uri.parse(matched.uriString)
            } else {
                Uri.parse(matched.uriString)
            }
        }.getOrNull()

        val targetPackage = when {
            appLabel.contains("instagram", true) -> "com.instagram.android"
            appLabel.contains("facebook", true) -> "com.facebook.katana"
            appLabel.contains("youtube", true) -> "com.google.android.youtube"
            else -> null
        }

        val launched = if (shareUri != null) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = matched.mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, fullDraft)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
            }
            val directOk = runCatching {
                context.startActivity(sendIntent)
                true
            }.getOrDefault(false)
            if (directOk) true else {
                val chooser = Intent.createChooser(
                    Intent(sendIntent).setPackage(null),
                    "Share video to $appLabel"
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(chooser); true }.getOrDefault(false)
            }
        } else false

        steps[2] = steps[2].copy(
            status = if (launched) "SUCCESS" else "BLOCKED",
            detail = if (launched) "Opened $appLabel share sheet (paused before publish)" else "Caption copied; share sheet unavailable"
        )
        val report = "Prepared '${matched.name}' ($sizeLabel) for $appLabel.\nTitle: $title\nCaption: $caption\nTags: $hashtags\n" +
            "Clipboard: ${if (copied) "Copied" else "Unavailable"} • Upload handoff: ${if (launched) "Opened (review & tap Post yourself)" else "Open $appLabel manually and paste caption"}."
        publish(MissionPhase.NEEDS_APPROVAL, false, "Ready for your final review before publishing.", draft = fullDraft)

        return VideoUploadPrepResult(
            success = true,
            videoItem = matched,
            targetApp = appLabel,
            title = title,
            caption = caption,
            hashtags = hashtags,
            clipboardCopied = copied,
            shareSheetLaunched = launched,
            reportText = report
        )
    }

    /**
     * Closed-loop AI Screen Navigation Agent (max 6 steps) obeying:
     * Understand → Analyse → Plan → Execute → Verify → Recover.
     * Halts immediately on Emergency Stop, financial/payment screens, or missing Accessibility.
     */
    suspend fun executeAutonomousUiMission(
        goal: String,
        targetAppName: String,
        appLauncher: AppLauncherManager,
        taskController: UltronTaskExecutionController,
        taskLogDao: TaskLogDao? = null,
        decideNextAction: suspend (goal: String, stepNumber: Int, screenReport: ScreenIntelligenceReport, history: List<String>) -> ScreenAgentDecision,
        onMissionUpdate: (AutonomousMissionSnapshot) -> Unit = {}
    ): AutonomousWorkflowReport = withContext(Dispatchers.Default) {
        val planId = "nav_${UUID.randomUUID().toString().take(8)}"
        val board = SharedExecutionBlackboard()
        val outcomes = mutableListOf<AutonomousStepOutcome>()
        val missionSteps = mutableListOf<AutonomousMissionStep>()
        val history = mutableListOf<String>()

        fun emit(phase: MissionPhase, running: Boolean, summary: String) {
            onMissionUpdate(AutonomousMissionSnapshot(planId, goal, phase, running, missionSteps.toList(), summary, updatedAtMs = System.currentTimeMillis()))
        }

        if (!UltronAccessibilityService.isConnected.value) {
            val msg = "Accessibility Service is disabled. Enable ULTRON UI Automation in Android Settings → Accessibility (or Setup Wizard) so ULTRON can see and control apps safely."
            missionSteps += AutonomousMissionStep(1, MissionPhase.VERIFY, "Check Accessibility", msg, "BLOCKED")
            outcomes += AutonomousStepOutcome("Verify Accessibility", false, msg)
            emit(MissionPhase.FAILED, false, msg)
            return@withContext AutonomousWorkflowReport(planId, goal, false, msg, outcomes, board)
        }

        taskController.awaitCheckpoint()
        if (targetAppName.isNotBlank()) {
            missionSteps += AutonomousMissionStep(1, MissionPhase.EXECUTE, "Launch $targetAppName", "Switching to target app", "RUNNING")
            emit(MissionPhase.EXECUTE, true, "Opening $targetAppName...")
            val (ok, label) = appLauncher.launchByNaturalName(targetAppName)
            missionSteps[0] = missionSteps[0].copy(status = if (ok) "SUCCESS" else "FAILED", detail = if (ok) "Opened $label" else "Could not open $targetAppName")
            outcomes += AutonomousStepOutcome("Launch $label", ok, if (ok) "Opened $label" else "Failed to launch $targetAppName")
            if (!ok) {
                emit(MissionPhase.FAILED, false, "Unable to launch $targetAppName.")
                return@withContext AutonomousWorkflowReport(planId, goal, false, "Unable to launch $targetAppName.", outcomes, board)
            }
            board.targetPackage = label
            UltronAccessibilityService.waitForPackageOrText(expectedPkgHint = targetAppName.lowercase(), timeoutMs = 2800L)
        }

        val maxSteps = 6
        var stepNum = 1
        var overallSuccess = false
        var finalMessage = "Reached step limit ($maxSteps) before confirming goal completion."

        while (stepNum <= maxSteps) {
            taskController.awaitCheckpoint()
            var snap = UltronAccessibilityService.refreshSnapshot()
            if (snap?.hasLoadingIndicator == true) {
                delay(1200L)
                snap = UltronAccessibilityService.refreshSnapshot()
            }
            val report = UltronScreenIntelligence.analyze(snap)
            board.screenSnapshot = snap

            // Hard Security Guard: never operate on financial/payment/PIN screens
            if (report.isSensitiveFinancialScreen) {
                finalMessage = "Security Pause: ${report.sensitiveReason} Complete this sensitive step manually."
                missionSteps += AutonomousMissionStep(missionSteps.size + 1, MissionPhase.NEEDS_APPROVAL, "Security Guard", finalMessage, "BLOCKED")
                outcomes += AutonomousStepOutcome("Security Guard", false, finalMessage)
                emit(MissionPhase.NEEDS_APPROVAL, false, finalMessage)
                return@withContext AutonomousWorkflowReport(planId, goal, false, finalMessage, outcomes, board)
            }

            // Safe auto-recovery for unexpected dismissible pop-ups
            if (report.hasPopupDialog && report.safeDismissCandidate != null) {
                val dismissed = UltronAccessibilityService.dismissSafePopup()
                if (dismissed != null) {
                    history += "Auto-dismissed popup via \"$dismissed\""
                    delay(500L)
                    continue
                }
            }

            if (report.hasErrorBanner) {
                finalMessage = "Detected app error banner on screen: \"${report.errorText}\". Stopping safely so you can inspect it."
                missionSteps += AutonomousMissionStep(missionSteps.size + 1, MissionPhase.VERIFY, "Error Detected", finalMessage, "FAILED")
                outcomes += AutonomousStepOutcome("Error Detection", false, finalMessage)
                emit(MissionPhase.FAILED, false, finalMessage)
                return@withContext AutonomousWorkflowReport(planId, goal, false, finalMessage, outcomes, board)
            }

            emit(MissionPhase.PLAN, true, "Analysing ${report.activePackage.ifBlank { "screen" }} (step $stepNum/$maxSteps)...")
            val decision = runCatching {
                decideNextAction(goal, stepNum, report, history)
            }.getOrElse { err ->
                ScreenAgentDecision("ABORT", "", "AI planner unavailable: ${err.localizedMessage ?: "error"}")
            }

            taskController.awaitCheckpoint()
            when (decision.action) {
                "DONE" -> {
                    overallSuccess = true
                    finalMessage = "Verified complete: ${decision.reason}"
                    missionSteps += AutonomousMissionStep(missionSteps.size + 1, MissionPhase.REPORT, "Goal Verified", decision.reason, "SUCCESS")
                    outcomes += AutonomousStepOutcome("Verify goal", true, finalMessage)
                    emit(MissionPhase.REPORT, false, finalMessage)
                    break
                }
                "NEEDS_USER" -> {
                    finalMessage = "Your approval/input is needed: ${decision.reason}"
                    missionSteps += AutonomousMissionStep(missionSteps.size + 1, MissionPhase.NEEDS_APPROVAL, "Awaiting You", decision.reason, "BLOCKED")
                    outcomes += AutonomousStepOutcome("User checkpoint", false, finalMessage)
                    emit(MissionPhase.NEEDS_APPROVAL, false, finalMessage)
                    break
                }
                "ABORT" -> {
                    finalMessage = "Stopped safely: ${decision.reason}"
                    missionSteps += AutonomousMissionStep(missionSteps.size + 1, MissionPhase.FAILED, "Aborted", decision.reason, "FAILED")
                    outcomes += AutonomousStepOutcome("Abort safely", false, finalMessage)
                    emit(MissionPhase.FAILED, false, finalMessage)
                    break
                }
                else -> {
                    val before = snap
                    val execOk = when (decision.action) {
                        "CLICK_TEXT" -> UltronAccessibilityService.performClickTextWithFallback(decision.target)
                        "TYPE_TEXT" -> UltronAccessibilityService.performTypeText(decision.target)
                        "SCROLL_DOWN" -> UltronAccessibilityService.performScrollDirection("DOWN")
                        "SCROLL_UP" -> UltronAccessibilityService.performScrollDirection("UP")
                        "BACK" -> UltronAccessibilityService.performBack()
                        "WAIT" -> { delay(900L); true }
                        else -> false
                    }
                    delay(650L)
                    val after = UltronAccessibilityService.refreshSnapshot()
                    val changed = UltronScreenIntelligence.hasScreenChanged(before, after)
                    val note = "${decision.action}('${decision.target.take(36)}') -> exec=$execOk changed=$changed"
                    history += note
                    val ok = execOk && (changed || decision.action == "WAIT")
                    missionSteps += AutonomousMissionStep(
                        missionSteps.size + 1,
                        MissionPhase.VERIFY,
                        "${decision.action}: ${decision.target.take(28).ifBlank { "screen" }}",
                        decision.reason.take(90),
                        if (ok) "SUCCESS" else "FAILED"
                    )
                    outcomes += AutonomousStepOutcome("Step $stepNum (${decision.action})", ok, note)
                    runCatching {
                        taskLogDao?.insert(
                            TaskLogEntity(
                                planId = planId,
                                stepOrder = stepNum,
                                agentName = "Autonomous Screen Agent",
                                title = "${decision.action} ${decision.target.take(30)}",
                                actionType = "SCREEN_${decision.action}",
                                status = if (ok) "SUCCESS" else "FAILED",
                                resultMessage = note
                            )
                        )
                    }
                    emit(MissionPhase.EXECUTE, true, "Step $stepNum/$maxSteps: ${decision.action} ${decision.target.take(28)}")
                }
            }
            stepNum++
        }

        if (!overallSuccess && missionSteps.lastOrNull()?.phase != MissionPhase.NEEDS_APPROVAL && missionSteps.lastOrNull()?.phase != MissionPhase.FAILED) {
            emit(MissionPhase.REPORT, false, finalMessage)
        }
        AutonomousWorkflowReport(planId, goal, overallSuccess, finalMessage, outcomes, board)
    }
}
