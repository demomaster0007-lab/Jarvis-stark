package com.example.service

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScreenUiElement(
    val text: String,
    val className: String,
    val clickable: Boolean,
    val editable: Boolean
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
        val root = rootInActiveWindow
        if (root == null) return _screenSnapshot.value

        val collected = mutableListOf<ScreenUiElement>()
        traverseNode(root, collected, depth = 0)
        val pkg = overridePkg?.takeIf { it.isNotBlank() } ?: root.packageName?.toString().orEmpty()
        val summary = collected
            .map { it.text }
            .distinct()
            .take(40)
            .joinToString(" | ")

        val snap = ScreenSnapshot(
            activePackage = pkg,
            elements = collected.take(60),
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
        if (node == null || depth > 14 || out.size >= 80) return
        val rawText = node.text?.toString()?.trim().orEmpty()
            .ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }
        if (rawText.isNotBlank()) {
            out.add(
                ScreenUiElement(
                    text = rawText.take(140),
                    className = node.className?.toString()?.substringAfterLast('.') ?: "View",
                    clickable = node.isClickable,
                    editable = node.isEditable
                )
            )
        }
        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i), out, depth + 1)
        }
    }

    fun clickElementByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(targetText)
        for (node in matches) {
            var cur: AccessibilityNodeInfo? = node
            while (cur != null) {
                if (cur.isClickable) {
                    return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                cur = cur.parent
            }
        }
        return false
    }

    fun scrollForward(): Boolean {
        val root = rootInActiveWindow ?: return false
        return findScrollable(root)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) ?: false
    }

    fun scrollBackward(): Boolean {
        val root = rootInActiveWindow ?: return false
        return findScrollable(root)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) ?: false
    }

    fun insertTextIntoFocused(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollable(node.getChild(i))
            if (found != null) return found
        }
        return null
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
            if (forward) instance?.scrollForward() == true else instance?.scrollBackward() == true
        fun performTypeText(text: String): Boolean = instance?.insertTextIntoFocused(text) ?: false
        fun performBack(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false
        fun performHome(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false
    }
}
