package com.max.assistant.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.max.assistant.vision.ScreenVisionEngine

/**
 * Module 4: User-authorized Screen Vision AccessibilityService.
 *
 * Reads visible text and clickable button labels when requested by the user,
 * and supports page scrolling. Never performs sensitive actions automatically.
 */
class MaxAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Event-driven updates kept minimal for battery & privacy.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    fun readCurrentScreen(): ScreenVisionEngine.ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val textParts = mutableListOf<String>()
        val buttonLabels = mutableListOf<String>()
        traverse(root, textParts, buttonLabels, depth = 0)
        val pkg = root.packageName?.toString().orEmpty()
        return ScreenVisionEngine.ScreenSnapshot(
            packageName = pkg,
            visibleText = textParts.distinct().joinToString("\n").take(4000),
            buttons = buttonLabels.distinct().take(25)
        )
    }

    fun performScroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return scrollNode(root, action)
    }

    private fun traverse(
        node: AccessibilityNodeInfo?,
        textOut: MutableList<String>,
        buttonsOut: MutableList<String>,
        depth: Int
    ) {
        if (node == null || depth > 24) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()

        if (text.isNotEmpty()) textOut.add(text)
        else if (desc.isNotEmpty()) textOut.add(desc)

        if (node.isClickable) {
            val label = text.ifEmpty { desc }
            if (label.isNotEmpty() && label.length <= 48) {
                buttonsOut.add(label)
            }
        }

        for (i in 0 until node.childCount) {
            traverse(node.getChild(i), textOut, buttonsOut, depth + 1)
        }
    }

    private fun scrollNode(node: AccessibilityNodeInfo?, action: Int): Boolean {
        if (node == null) return false
        if (node.isScrollable && node.performAction(action)) return true
        for (i in 0 until node.childCount) {
            if (scrollNode(node.getChild(i), action)) return true
        }
        return false
    }

    companion object {
        @Volatile
        var instance: MaxAccessibilityService? = null
            private set
    }
}
