package com.example.engine

import android.content.Context
import android.net.Uri
import com.example.data.local.TaskLogDao
import com.example.data.local.TaskLogEntity
import com.example.service.ScreenSnapshot
import com.example.service.UltronAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SharedExecutionBlackboard(
    var foundFile: ManagedFileItem? = null,
    var renamedFile: ManagedFileItem? = null,
    var targetPackage: String? = null,
    var screenSnapshot: ScreenSnapshot? = null,
    var apiSummary: String? = null,
    var telemetrySnapshot: DeviceTelemetry? = null
)

data class AutonomousStepOutcome(
    val stepTitle: String,
    val succeeded: Boolean,
    val evidence: String,
    val retriesUsed: Int = 0
)

data class AutonomousWorkflowReport(
    val planId: String,
    val goal: String,
    val overallSuccess: Boolean,
    val finalSummary: String,
    val stepOutcomes: List<AutonomousStepOutcome>,
    val blackboard: SharedExecutionBlackboard
)

/**
 * Coordinated Multi-Step Autonomous Agent Loop:
 * - Decomposes complex goals into parallel read-only tasks and sequential stateful steps
 * - Maintains SharedExecutionBlackboard so step outputs flow automatically into subsequent steps
 * - Performs permission pre-checks, post-action verification, and bounded retry recovery (max 2 retries)
 * - Never fabricates success if a permission or file is missing
 */
object UltronAutonomousAgentLoop {

    suspend fun executeCompoundFileRenameAndPlay(
        context: Context,
        fileManager: FileManagerEngine,
        safGrantedTreeUris: List<Uri>,
        searchQuery: String,
        requestedNewName: String?,
        mediaHint: String,
        taskLogDao: TaskLogDao? = null,
        onPlayFile: suspend (ManagedFileItem) -> Boolean
    ): AutonomousWorkflowReport = withContext(Dispatchers.IO) {
        val planId = "auto_${UUID.randomUUID().toString().take(8)}"
        val board = SharedExecutionBlackboard()
        val outcomes = mutableListOf<AutonomousStepOutcome>()

        suspend fun logStep(order: Int, title: String, actionType: String, status: String, details: String) {
            runCatching {
                taskLogDao?.insert(
                    TaskLogEntity(
                        planId = planId,
                        stepOrder = order,
                        agentName = "Autonomous File & Media Engine",
                        title = title,
                        actionType = actionType,
                        status = status,
                        resultMessage = details
                    )
                )
            }
        }

        // STEP 1 (Parallel read-only file discovery across Vault & granted SAF trees)
        logStep(1, "Scan Vault & SAF Downloads", "FILE_DISCOVERY", "RUNNING", "Scanning authorized storage locations...")
        val allDiscovered = coroutineScope {
            val vaultTask = async { fileManager.listVaultFiles() }
            val safTasks = safGrantedTreeUris.map { tree ->
                async { fileManager.listSafTreeFiles(tree) }
            }
            (listOf(vaultTask) + safTasks).awaitAll().flatten()
        }

        val targetCat = if (mediaHint.equals("AUDIO", ignoreCase = true)) "AUDIO" else "VIDEO"
        val matched = FileManagerEngine.findNewestMatchingFile(allDiscovered, searchQuery, targetCat)
        if (matched == null) {
            val msg = if (safGrantedTreeUris.isEmpty()) {
                "No matching ${targetCat.lowercase()} found in ULTRON Vault, and no Android Downloads/Media folder is granted via SAF yet. Open File Manager and grant folder access first."
            } else {
                "Scanned ${allDiscovered.size} authorized file(s), but found no matching ${targetCat.lowercase()} for '$searchQuery'."
            }
            logStep(1, "Scan Vault & SAF Downloads", "FILE_DISCOVERY", "FAILED", msg)
            outcomes += AutonomousStepOutcome("Locate target file", false, msg)
            return@withContext AutonomousWorkflowReport(planId, searchQuery, false, msg, outcomes, board)
        }

        board.foundFile = matched
        val discoveryMsg = "Located '${matched.name}' (${FileManagerEngine.formatBytes(matched.sizeBytes)}) in ${if (matched.isInVault) "ULTRON Vault" else "SAF Storage"}."
        logStep(1, "Scan Vault & SAF Downloads", "FILE_DISCOVERY", "SUCCESS", discoveryMsg)
        outcomes += AutonomousStepOutcome("Locate target file", true, discoveryMsg)

        // STEP 2 (Rename with bounded collision retry)
        val ext = matched.name.substringAfterLast('.', if (targetCat == "AUDIO") "mp3" else "mp4")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val baseDesired = requestedNewName?.trim()?.takeIf { it.isNotBlank() }
            ?: "ultron_${targetCat.lowercase()}_$stamp.$ext"

        var renameAttempts = 0
        var renamedItem: ManagedFileItem? = null
        var lastError = ""
        while (renameAttempts <= 2 && renamedItem == null) {
            val candidateName = if (renameAttempts == 0) {
                baseDesired
            } else {
                val baseNoExt = baseDesired.substringBeforeLast('.')
                val desiredExt = baseDesired.substringAfterLast('.', ext)
                "${baseNoExt}_$renameAttempts.$desiredExt"
            }
            val res = fileManager.renameManagedFile(matched, candidateName)
            if (res.isSuccess) {
                renamedItem = res.getOrThrow()
            } else {
                lastError = res.exceptionOrNull()?.message ?: "Rename failed"
                renameAttempts++
            }
        }

        if (renamedItem == null) {
            val errMsg = "Could not rename '${matched.name}': $lastError"
            logStep(2, "Rename File", "FILE_RENAME", "FAILED", errMsg)
            outcomes += AutonomousStepOutcome("Rename file", false, errMsg, retriesUsed = renameAttempts)
            return@withContext AutonomousWorkflowReport(planId, searchQuery, false, errMsg, outcomes, board)
        }

        board.renamedFile = renamedItem
        val renameEvidence = "Verified renamed '${matched.name}' -> '${renamedItem.name}'."
        logStep(2, "Rename File", "FILE_RENAME", "SUCCESS", renameEvidence)
        outcomes += AutonomousStepOutcome("Rename file", true, renameEvidence, retriesUsed = renameAttempts)

        // STEP 3 (Play renamed file via Media3 Theater / Player & verify handoff)
        logStep(3, "Launch Media Playback", "MEDIA_PLAY", "RUNNING", "Starting playback for '${renamedItem.name}'...")
        val played = runCatching { onPlayFile(renamedItem) }.getOrDefault(false)
        if (!played) {
            val playErr = "File renamed to '${renamedItem.name}', but media player could not open its URI."
            logStep(3, "Launch Media Playback", "MEDIA_PLAY", "FAILED", playErr)
            outcomes += AutonomousStepOutcome("Play renamed file", false, playErr)
            return@withContext AutonomousWorkflowReport(planId, searchQuery, false, playErr, outcomes, board)
        }

        val playEvidence = "Now playing '${renamedItem.name}' inside ULTRON Media Engine."
        logStep(3, "Launch Media Playback", "MEDIA_PLAY", "SUCCESS", playEvidence)
        outcomes += AutonomousStepOutcome("Play renamed file", true, playEvidence)

        AutonomousWorkflowReport(
            planId = planId,
            goal = "Find, rename & play ${targetCat.lowercase()}",
            overallSuccess = true,
            finalSummary = "Completed all 3 steps: located '${matched.name}', renamed it to '${renamedItem.name}', and started playback.",
            stepOutcomes = outcomes,
            blackboard = board
        )
    }

    suspend fun executeSocialInteractionVerified(
        unlike: Boolean,
        appHint: String = "",
        appLauncher: AppLauncherManager? = null,
        taskLogDao: TaskLogDao? = null
    ): AutonomousWorkflowReport = withContext(Dispatchers.Default) {
        val planId = "ui_${UUID.randomUUID().toString().take(8)}"
        val board = SharedExecutionBlackboard()
        val outcomes = mutableListOf<AutonomousStepOutcome>()

        if (!UltronAccessibilityService.isConnected.value) {
            val msg = "ULTRON Accessibility Service is disabled. Enable it in Android Settings -> Accessibility before controlling third-party app screens."
            outcomes += AutonomousStepOutcome("Verify Accessibility Service", false, msg)
            return@withContext AutonomousWorkflowReport(planId, "Social interaction", false, msg, outcomes, board)
        }

        if (appHint.isNotBlank() && appLauncher != null) {
            val (launched, label) = appLauncher.launchByNaturalName(appHint)
            outcomes += AutonomousStepOutcome("Switch to $label", launched, if (launched) "Launched $label" else "Failed to launch $appHint")
            if (launched) {
                UltronAccessibilityService.waitForPackageOrText(expectedPkgHint = appHint.lowercase(), timeoutMs = 2500L)
            }
        }

        // Wait briefly if screen currently shows a loading spinner
        var snap = UltronAccessibilityService.refreshSnapshot()
        if (snap?.hasLoadingIndicator == true) {
            delay(1400L)
            snap = UltronAccessibilityService.refreshSnapshot()
        }
        board.screenSnapshot = snap
        if (snap != null && snap.detectedErrorText.isNotBlank()) {
            val errMsg = "Screen error detected (${snap.detectedErrorText}) in ${snap.activePackage}. Aborted action safely."
            outcomes += AutonomousStepOutcome("Inspect screen state", false, errMsg)
            return@withContext AutonomousWorkflowReport(planId, "Social interaction", false, errMsg, outcomes, board)
        }

        // Attempt action with 1 scroll-recovery retry if target not initially visible
        var attempt = 0
        var (ok, evidence) = UltronAccessibilityService.performLikeUnlike(unlike)
        while (!ok && attempt < 1) {
            UltronAccessibilityService.performScroll(forward = true)
            delay(650L)
            val retryRes = UltronAccessibilityService.performLikeUnlike(unlike)
            ok = retryRes.first
            evidence = retryRes.second
            attempt++
        }

        runCatching {
            taskLogDao?.insert(
                TaskLogEntity(
                    planId = planId,
                    stepOrder = 1,
                    agentName = "App Control Agent",
                    title = if (unlike) "Unlike Visible Post" else "Like Visible Post",
                    actionType = "ACCESSIBILITY_CLICK",
                    status = if (ok) "SUCCESS" else "FAILED",
                    resultMessage = evidence
                )
            )
        }
        outcomes += AutonomousStepOutcome(if (unlike) "Unlike post" else "Like post", ok, evidence, retriesUsed = attempt)
        AutonomousWorkflowReport(planId, "Social interaction", ok, evidence, outcomes, board)
    }

    /**
     * Runs safe read-only pre-flight checks in parallel so the AI Brain receives fresh grounded
     * screen/system/memory context without blocking main thread.
     */
    suspend fun gatherParallelGroundedContext(
        context: Context,
        query: String,
        systemController: DeviceController,
        memoryDao: com.example.data.local.MemoryDao
    ): SharedExecutionBlackboard = coroutineScope {
        val board = SharedExecutionBlackboard()
        val snapJob = async(Dispatchers.Default) {
            runCatching { UltronAccessibilityService.refreshSnapshot() }.getOrNull()
        }
        val sysJob = async(Dispatchers.IO) {
            runCatching { systemController.refresh() }.getOrNull()
        }
        val memJob = async(Dispatchers.IO) {
            runCatching { UltronMemoryEngine.searchSemantic(memoryDao, query, limit = 5, touchHits = false) }
                .getOrDefault(emptyList())
        }
        board.screenSnapshot = snapJob.await()
        board.telemetrySnapshot = sysJob.await()
        val hits = memJob.await()
        if (hits.isNotEmpty()) {
            board.apiSummary = hits.joinToString("; ") { "${it.entity.keyLabel}=${it.entity.value}" }
        }
        board
    }
}
