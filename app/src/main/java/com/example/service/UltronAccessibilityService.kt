package com.example.service

import android.accessibilityservice.AccessibilityService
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
    val scrollable: Boolean = false
)

data class ScreenSnapshot(
    val activePackage: String = "",
    val elements: List<ScreenUiElement> = emptyList(),
    val visibleTextSummary: String = "",
    val capturedAt: Long = 0L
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
        traverseNode(root, collected, depth = 0)
        val pkg = overridePkg?.takeIf { it.isNotBlank() } ?: root.packageName?.toString().orEmpty()
        val summary = collected
            .map { it.text.ifBlank { it.hint } }
            .filter { it.isNotBlank() }
            .distinct()
            .take(40)
            .joinToString(" | ")

        val snap = ScreenSnapshot(
            activePackage = pkg,
            elements = collected.take(70),
            visibleTextSummary = summary,
            capturedAt = System.currentTimeMillis()
        )
        _screenSnapshot.value = snap
        return snap
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo?,
        out: MutableList<ScreenUiElement>,
        depth: Int
    ) {
        if (node == null || depth > 16 || out.size >= 90) return
        val rawText = node.text?.toString()?.trim().orEmpty()
            .ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }
        val hintText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim().orEmpty()
        } else ""
        val resId = node.viewIdResourceName?.substringAfterLast('/')?.trim().orEmpty()

        if (rawText.isNotBlank() || hintText.isNotBlank() || node.isEditable || (node.isClickable && resId.isNotBlank())) {
            val display = rawText.ifBlank { hintText }.ifBlank { resId }
            out.add(
                ScreenUiElement(
                    text = display.take(140),
                    className = node.className?.toString()?.substringAfterLast('.') ?: "View",
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    resourceId = resId,
                    hint = hintText.take(80),
                    scrollable = node.isScrollable
                )
            )
        }
        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i), out, depth + 1)
        }
    }

    fun clickElementByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val query = targetText.trim()
        if (query.isBlank()) return false

        // 1. Android built-in text/description match
        val directMatches = root.findAccessibilityNodeInfosByText(query)
        for (node in directMatches) {
            if (tryClickNodeOrAncestor(node)) return true
        }

        // 2. Fuzzy case-insensitive tree scan across text, contentDescription, hintText, resourceId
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
        if (scrollables.isEmpty()) return false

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
        return false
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
