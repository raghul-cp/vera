package com.vera.open.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional Android Accessibility Service giving Vera full hands-free voice control
 * over navigation (home/back/recents/notifications/quick settings), scrolling,
 * reading screen text, tapping labeled controls, screenshots, and locking screen.
 */
class VeraAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun performNav(key: String): Boolean {
        val action = when (key.lowercase()) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings" -> GLOBAL_ACTION_QUICK_SETTINGS
            "screenshot" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_TAKE_SCREENSHOT else return false
            "lock" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_LOCK_SCREEN else return false
            else -> return false
        }
        return performGlobalAction(action)
    }

    fun scroll(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val cy = dm.heightPixels / 2f
        val path = Path()
        when (direction.lowercase()) {
            "down" -> {
                path.moveTo(cx, dm.heightPixels * 0.72f)
                path.lineTo(cx, dm.heightPixels * 0.25f)
            }
            "up" -> {
                path.moveTo(cx, dm.heightPixels * 0.28f)
                path.lineTo(cx, dm.heightPixels * 0.75f)
            }
            "left" -> {
                path.moveTo(dm.widthPixels * 0.8f, cy)
                path.lineTo(dm.widthPixels * 0.2f, cy)
            }
            "right" -> {
                path.moveTo(dm.widthPixels * 0.2f, cy)
                path.lineTo(dm.widthPixels * 0.8f, cy)
            }
            else -> return false
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun readVisibleTextSummary(maxChars: Int = 280): String {
        val root = rootInActiveWindow ?: return "I can't see anything on screen right now, boss."
        val collected = mutableListOf<String>()
        collectText(root, collected, 18)
        if (collected.isEmpty()) return "The screen looks empty, boss."
        return collected.joinToString(". ").take(maxChars)
    }

    fun tapByLabel(label: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = label.trim().lowercase()
        val matches = root.findAccessibilityNodeInfosByText(target)
        val clickable = matches.firstOrNull { it.isClickable } ?: matches.firstOrNull()?.parent
        return clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>, limit: Int) {
        if (node == null || out.size >= limit) return
        val txt = (node.text ?: node.contentDescription)?.toString()?.trim()
        if (!txt.isNullOrBlank() && txt.length in 2..90 && txt !in out) {
            out.add(txt)
        }
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), out, limit)
            if (out.size >= limit) break
        }
    }

    companion object {
        @Volatile
        var instance: VeraAccessibilityService? = null
            private set

        val isEnabled: Boolean
            get() = instance != null
    }
}
