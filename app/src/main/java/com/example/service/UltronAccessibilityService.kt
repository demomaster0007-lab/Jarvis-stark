package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScreenUiElement(
    val text: String,
    val className: String,
    val clickable: Boolean,
    val editable: Boolean,
    val resourceId: String = "",
    val hint: String = "",
    val scrollable: Boolean = false,
    val isCheckable: Boolean = false,
    val isChecked: Boolean = false,
    val boundsLeft: Int = 0,
    val boundsTop: Int = 0,
    val boundsRight: Int = 0,
    val boundsBottom: Int = 0
) {
    val centerX: Float get() = (boundsLeft + boundsRight) / 2f
    val centerY: Float get() = (boundsTop + boundsBottom) / 2f
    val hasValidBounds: Boolean get() = boundsRight > boundsLeft && boundsBottom > boundsTop
}

data class ScreenSnapshot(
    val activePackage: String = "",
    val elements: List<ScreenUiElement> = emptyList(),
    val visibleTextSummary: String = "",
    val capturedAt: Long = 0L,
    val hasLoadingIndicator: Boolean = false,
    val detectedErrorText: String = "",
    val windowTitle: String = ""
)

class UltronAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        captureActiveScreen()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg == packageName) return
        captureActiveScreen(pkg)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    fun captureActiveScreen(overridePkg: String? = null): ScreenSnapshot {
        val root = rootInActiveWindow ?: return _screenSnapshot.value

        val collected = mutableListOf<ScreenUiElement>()
        val loadingDetected = booleanArrayOf(false)
        traverseNode(root, collected, depth = 0, loadingFlag = loadingDetected)
        val pkg = overridePkg?.takeIf { it.isNotBlank() } ?: root.packageName?.toString().orEmpty()
        val summary = collected
            .map { it.text.ifBlank { it.hint } }
            .filter { it.isNotBlank() }
            .distinct()
            .take(40)
            .joinToString(" | ")

        val errorHints = listOf(
            "something went wrong", "try again", "no internet", "network error",
            "connection lost", "couldn't load", "unable to load", "retry"
        )
        val detectedError = collected
            .map { it.text }
            .firstOrNull { txt -> errorHints.any { hint -> txt.lowercase().contains(hint) } }
            .orEmpty()

        val title = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            root.window?.title?.toString().orEmpty()
        } else ""

        val snap = ScreenSnapshot(
            activePackage = pkg,
            elements = collected.take(80),
            visibleTextSummary = summary,
            capturedAt = System.currentTimeMillis(),
            hasLoadingIndicator = loadingDetected[0],
            detectedErrorText = detectedError,
            windowTitle = title
        )
        _screenSnapshot.value = snap
        return snap
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo?,
        out: MutableList<ScreenUiElement>,
        depth: Int,
        loadingFlag: BooleanArray
    ) {
        if (node == null || depth > 16 || out.size >= 100) return
        val clsSimple = node.className?.toString()?.substringAfterLast('.') ?: "View"
        if (clsSimple.contains("ProgressBar", ignoreCase = true) && node.isVisibleToUser) {
            loadingFlag[0] = true
        }
        val rawText = node.text?.toString()?.trim().orEmpty()
            .ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }
        val hintText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim().orEmpty()
        } else ""
        val resId = node.viewIdResourceName?.substringAfterLast('/')?.trim().orEmpty()

        if (rawText.isNotBlank() || hintText.isNotBlank() || node.isEditable || (node.isClickable && resId.isNotBlank())) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val display = rawText.ifBlank { hintText }.ifBlank { resId }
            out.add(
                ScreenUiElement(
                    text = display.take(140),
                    className = clsSimple,
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    resourceId = resId,
                    hint = hintText.take(80),
                    scrollable = node.isScrollable,
                    isCheckable = node.isCheckable,
                    isChecked = node.isChecked,
                    boundsLeft = rect.left,
                    boundsTop = rect.top,
                    boundsRight = rect.right,
                    boundsBottom = rect.bottom
                )
            )
        }
        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i), out, depth + 1, loadingFlag)
        }
    }

    fun clickElementByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val query = targetText.trim()
        if (query.isBlank()) return false

        val directMatches = root.findAccessibilityNodeInfosByText(query)
        for (node in directMatches) {
            if (tryClickNodeOrAncestor(node)) return true
        }

        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        collectAllNodes(root, allNodes, depth = 0)
        val qLower = query.lowercase()

        val exactCandidate = allNodes.firstOrNull { node ->
            extractNodeLabels(node).any { it.equals(qLower, ignoreCase = true) }
        }
        if (exactCandidate != null && tryClickNodeOrAncestor(exactCandidate)) return true

        val containsCandidate = allNodes.firstOrNull { node ->
            extractNodeLabels(node).any { it.lowercase().contains(qLower) }
        }
        if (containsCandidate != null && tryClickNodeOrAncestor(containsCandidate)) return true

        return false
    }

    fun longPressElementByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val query = targetText.trim().lowercase()
        if (query.isBlank()) return false
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        collectAllNodes(root, allNodes, depth = 0)
        val target = allNodes.firstOrNull { node ->
            extractNodeLabels(node).any { it.lowercase().contains(query) }
        } ?: return false
        var cur: AccessibilityNodeInfo? = target
        var hops = 0
        while (cur != null && hops < 8) {
            if (cur.isLongClickable && cur.isEnabled) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return true
            }
            cur = cur.parent
            hops++
        }
        return false
    }

    fun dispatchTapCoordinates(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun dispatchDragAndDrop(fromX: Float, fromY: Float, toX: Float, toY: Float, durationMs: Long = 480L): Boolean {
        val path = Path().apply {
            moveTo(fromX, fromY)
            lineTo(toX, toY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(180L, 1400L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun dispatchSwipeGesture(direction: String): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat().coerceAtLeast(360f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(640f)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val (sx, sy, ex, ey) = when (direction.uppercase()) {
            "DOWN" -> listOf(cx, h * 0.72f, cx, h * 0.28f)
            "UP" -> listOf(cx, h * 0.28f, cx, h * 0.72f)
            "LEFT" -> listOf(w * 0.80f, cy, w * 0.20f, cy)
            "RIGHT" -> listOf(w * 0.20f, cy, w * 0.80f, cy)
            else -> listOf(cx, h * 0.72f, cx, h * 0.28f)
        }
        return dispatchDragAndDrop(sx, sy, ex, ey, durationMs = 280L)
    }

    fun performLikeUnlikeOnActiveScreen(unlike: Boolean): Pair<Boolean, String> {
        val snapBefore = captureActiveScreen()
        val keywords = if (unlike) {
            listOf("liked", "unlike", "remove like")
        } else {
            listOf("like", "love", "heart", "thumbs up")
        }
        val root = rootInActiveWindow ?: return false to "Accessibility root window is not active."
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        collectAllNodes(root, allNodes, depth = 0)

        val candidate = allNodes.firstOrNull { node ->
            val labels = extractNodeLabels(node).map { it.lowercase() }
            val matchesKeyword = labels.any { lbl -> keywords.any { kw -> lbl == kw || lbl.startsWith("$kw ") || lbl.contains(kw) } }
            val stateOk = if (unlike) {
                node.isChecked || labels.any { it.contains("liked") || it.contains("unlike") }
            } else {
                !node.isChecked && labels.none { it.contains("liked") && !it.contains("not liked") }
            }
            matchesKeyword && stateOk && (node.isClickable || node.parent?.isClickable == true)
        } ?: return false to if (unlike) {
            "No already-liked button detected on ${snapBefore.activePackage.ifBlank { "current screen" }}."
        } else {
            "No Like button detected on ${snapBefore.activePackage.ifBlank { "current screen" }}."
        }

        val clicked = tryClickNodeOrAncestor(candidate)
        if (!clicked) return false to "Found target button but OS rejected Accessibility click."

        val snapAfter = captureActiveScreen()
        val beforeCheckedCount = snapBefore.elements.count { it.isChecked }
        val afterCheckedCount = snapAfter.elements.count { it.isChecked }
        val textChanged = snapBefore.visibleTextSummary != snapAfter.visibleTextSummary || beforeCheckedCount != afterCheckedCount
        return true to if (textChanged) {
            "Verified UI state updated (${if (unlike) "Unliked" else "Liked"}) in ${snapAfter.activePackage}."
        } else {
            "Clicked ${if (unlike) "Unlike" else "Like"} control in ${snapAfter.activePackage}; verify visual state on screen."
        }
    }

    private fun tryClickNodeOrAncestor(start: AccessibilityNodeInfo?): Boolean {
        var cur: AccessibilityNodeInfo? = start
        var hops = 0
        while (cur != null && hops < 8) {
            if (cur.isClickable && cur.isEnabled) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            cur = cur.parent
            hops++
        }
        return start?.isEnabled == true && start.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun findNodeCenterByText(targetText: String): Pair<Float, Float>? {
        val root = rootInActiveWindow ?: return null
        val qLower = targetText.trim().lowercase()
        if (qLower.isBlank()) return null
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        collectAllNodes(root, allNodes, depth = 0)
        val match = allNodes.firstOrNull { node ->
            extractNodeLabels(node).any { it.equals(qLower, ignoreCase = true) }
        } ?: allNodes.firstOrNull { node ->
            extractNodeLabels(node).any { it.lowercase().contains(qLower) }
        } ?: return null
        val rect = Rect()
        match.getBoundsInScreen(rect)
        return if (rect.right > rect.left && rect.bottom > rect.top) {
            (rect.left + rect.right) / 2f to (rect.top + rect.bottom) / 2f
        } else null
    }

    fun clickTextWithFallback(targetText: String): Boolean {
        if (clickElementByText(targetText)) return true
        val center = findNodeCenterByText(targetText) ?: return false
        return dispatchTapCoordinates(center.first, center.second)
    }

    /**
     * Dismisses only harmless non-destructive popups ("Not now", "Maybe later", "Skip", "Dismiss", "Close").
     * Never clicks financial, delete, send, or broad-permission accept buttons.
     */
    fun dismissSafePopup(): String? {
        val safeLabels = listOf("Not now", "Maybe later", "Skip", "Dismiss", "No thanks", "Close")
        val snap = captureActiveScreen()
        val match = snap.elements.firstOrNull { el ->
            el.clickable && safeLabels.any { lbl -> el.text.equals(lbl, ignoreCase = true) }
        } ?: return null
        return if (clickTextWithFallback(match.text)) match.text else null
    }

    private fun extractNodeLabels(node: AccessibilityNodeInfo): List<String> {
        val list = mutableListOf<String>()
        node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(list::add)
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(list::add)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(list::add)
        }
        node.viewIdResourceName?.substringAfterLast('/')?.trim()?.takeIf { it.isNotBlank() }?.let {
            list.add(it.replace('_', ' '))
        }
        return list
    }

    fun scrollDirection(direction: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollables = mutableListOf<AccessibilityNodeInfo>()
        collectScrollables(root, scrollables, depth = 0)
        if (scrollables.isEmpty()) {
            return dispatchSwipeGesture(direction)
        }

        val dir = direction.uppercase()
        val actionId = when (dir) {
            "UP" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id
            "DOWN" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id
            "LEFT" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.id
            "RIGHT" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.id
            else -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }
        val legacyFallback = when (dir) {
            "UP", "LEFT" -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            else -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }

        for (node in scrollables) {
            val supportedIds = node.actionList.map { it.id }
            if (actionId in supportedIds && node.performAction(actionId)) return true
            if (node.performAction(legacyFallback)) return true
        }
        return dispatchSwipeGesture(direction)
    }

    fun scrollForward(): Boolean = scrollDirection("DOWN")
    fun scrollBackward(): Boolean = scrollDirection("UP")

    fun insertTextIntoField(text: String, fieldHint: String = ""): Boolean {
        val root = rootInActiveWindow ?: return false
        val hintLower = fieldHint.trim().lowercase()

        var targetNode = if (hintLower.isBlank()) {
            root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
        } else null

        if (targetNode == null) {
            val allNodes = mutableListOf<AccessibilityNodeInfo>()
            collectAllNodes(root, allNodes, depth = 0)
            val editables = allNodes.filter { it.isEditable && it.isEnabled }
            targetNode = if (hintLower.isNotBlank()) {
                editables.firstOrNull { n ->
                    extractNodeLabels(n).any { it.lowercase().contains(hintLower) }
                } ?: editables.firstOrNull()
            } else {
                editables.firstOrNull()
            }
        }

        val node = targetNode ?: return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun collectAllNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > 16 || out.size >= 160) return
        out.add(node)
        for (i in 0 until node.childCount) {
            collectAllNodes(node.getChild(i), out, depth + 1)
        }
    }

    private fun collectScrollables(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > 16) return
        if (node.isScrollable && node.isEnabled) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectScrollables(node.getChild(i), out, depth + 1)
        }
    }

    companion object {
        @Volatile
        private var instance: UltronAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _screenSnapshot = MutableStateFlow(ScreenSnapshot())
        val screenSnapshot: StateFlow<ScreenSnapshot> = _screenSnapshot.asStateFlow()

        fun refreshSnapshot(): ScreenSnapshot? = instance?.captureActiveScreen()
        fun performClickText(label: String): Boolean = instance?.clickElementByText(label) ?: false
        fun performClickTextWithFallback(label: String): Boolean = instance?.clickTextWithFallback(label) ?: false
        fun dismissSafePopup(): String? = instance?.dismissSafePopup()
        fun performLongPressText(label: String): Boolean = instance?.longPressElementByText(label) ?: false
        fun performTapAt(x: Float, y: Float): Boolean = instance?.dispatchTapCoordinates(x, y) ?: false
        fun performGestureSwipe(direction: String): Boolean = instance?.dispatchSwipeGesture(direction) ?: false
        fun performDragAndDrop(fromX: Float, fromY: Float, toX: Float, toY: Float): Boolean =
            instance?.dispatchDragAndDrop(fromX, fromY, toX, toY) ?: false
        fun performLikeUnlike(unlike: Boolean = false): Pair<Boolean, String> =
            instance?.performLikeUnlikeOnActiveScreen(unlike)
                ?: (false to "ULTRON Accessibility Service is not enabled.")
        fun performScroll(forward: Boolean = true): Boolean =
            instance?.scrollDirection(if (forward) "DOWN" else "UP") ?: false
        fun performScrollDirection(direction: String): Boolean =
            instance?.scrollDirection(direction) ?: false
        fun performTypeText(text: String, fieldHint: String = ""): Boolean =
            instance?.insertTextIntoField(text, fieldHint) ?: false
        fun performBack(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false
        fun performHome(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false
        fun performRecents(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) ?: false
        fun performOpenNotifications(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) ?: false

        fun performTakeScreenshot(): Boolean {
            val svc = instance ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                svc.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            } else {
                false
            }
        }

        suspend fun waitForPackageOrText(
            expectedPkgHint: String = "",
            expectedText: String = "",
            timeoutMs: Long = 3500L
        ): ScreenSnapshot? {
            val deadline = System.currentTimeMillis() + timeoutMs
            val pkgHint = expectedPkgHint.trim().lowercase()
            val textHint = expectedText.trim().lowercase()
            while (System.currentTimeMillis() < deadline) {
                val snap = refreshSnapshot()
                if (snap != null) {
                    val pkgMatch = pkgHint.isBlank() || snap.activePackage.lowercase().contains(pkgHint)
                    val txtMatch = textHint.isBlank() || snap.elements.any {
                        it.text.lowercase().contains(textHint) || it.hint.lowercase().contains(textHint)
                    }
                    if (pkgMatch && txtMatch && snap.elements.isNotEmpty()) {
                        return snap
                    }
                }
                delay(250L)
            }
            return refreshSnapshot()
        }
    }
}
