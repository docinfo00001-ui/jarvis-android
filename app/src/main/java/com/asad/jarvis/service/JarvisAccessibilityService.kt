package com.asad.jarvis.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.asad.jarvis.JarvisApplication

/**
 * Authorized Accessibility Service:
 * - Tracks the foreground application package name for context-aware assistance.
 * - Exposes safe helpers to click labeled elements, read visible text, and scroll.
 * - Never accesses private app data directly or bypasses OS security.
 */
class JarvisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            (application as? JarvisApplication)?.securityManager?.lastForegroundApp = pkg
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun readVisibleTextSummary(maxChars: Int = 1500): String {
        val root = rootInActiveWindow ?: return "No active window accessible."
        val sb = StringBuilder()
        collectText(root, sb, maxChars)
        return sb.toString().ifBlank { "No readable text found on current screen." }
    }

    fun clickNodeByText(label: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(label) ?: return false
        for (node in matches) {
            if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            var parent = node.parent
            while (parent != null) {
                if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
                parent = parent.parent
            }
        }
        return false
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: StringBuilder, maxChars: Int) {
        if (node == null || out.length >= maxChars) return
        val txt = node.text?.toString()?.trim()
        if (!txt.isNullOrEmpty()) {
            out.append(txt).append(' ')
        }
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), out, maxChars)
        }
    }

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set
    }
}
