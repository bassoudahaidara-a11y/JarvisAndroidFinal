package com.bassouda.jarvis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Actions d'accessibilité : lecture, clic, saisie, gestes et boutons système. */
// CI validation includes the expanded gesture service.
class JarvisAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: JarvisAccessibilityService? = null }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun dumpScreen(): String {
        val root = rootInActiveWindow ?: return "Écran illisible."
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo?, d: Int) {
            if (n == null || d > 30 || sb.length > 9000) return
            val txt = n.text?.toString() ?: n.contentDescription?.toString()
            if (!txt.isNullOrBlank()) {
                sb.append(if (n.isClickable) "[cliquable] " else "")
                    .append(if (n.isEditable) "[champ] " else "")
                    .append(txt.take(160)).append('\n')
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), d + 1)
        }
        walk(root, 0)
        return sb.toString().ifBlank { "Aucun texte accessible sur cet écran." }
    }

    fun clickText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(text)
        for (n in nodes) {
            var x: AccessibilityNodeInfo? = n
            while (x != null && !x.isClickable) x = x.parent
            if (x != null && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        return false
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val b = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)
    }

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        fun find(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (n == null) return null
            if (n.isScrollable) return n
            for (i in 0 until n.childCount) find(n.getChild(i))?.let { return it }
            return null
        }
        val node = find(root) ?: return swipe(if (forward) "up" else "down")
        return node.performAction(
            if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        )
    }

    fun tap(x: Float, y: Float): Boolean {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        if (x !in 0f..w || y !in 0f..h) return false
        val path = Path().apply { moveTo(x, y) }
        return dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 90)).build(), null, null)
    }

    fun longPress(x: Float, y: Float): Boolean {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        if (x !in 0f..w || y !in 0f..h) return false
        val path = Path().apply { moveTo(x, y) }
        return dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 900)).build(), null, null)
    }

    fun swipe(direction: String, distancePercent: Float = 0.62f): Boolean {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        val distance = distancePercent.coerceIn(0.2f, 0.85f)
        val cx = w / 2f
        val cy = h / 2f
        val path = Path()
        when (direction.lowercase()) {
            "up", "haut" -> { path.moveTo(cx, cy + h * distance / 2); path.lineTo(cx, cy - h * distance / 2) }
            "down", "bas" -> { path.moveTo(cx, cy - h * distance / 2); path.lineTo(cx, cy + h * distance / 2) }
            "left", "gauche" -> { path.moveTo(cx + w * distance / 2, cy); path.lineTo(cx - w * distance / 2, cy) }
            "right", "droite" -> { path.moveTo(cx - w * distance / 2, cy); path.lineTo(cx + w * distance / 2, cy) }
            else -> return false
        }
        return dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 350)).build(), null, null)
    }

    fun drag(startX: Float, startY: Float, endX: Float, endY: Float): Boolean {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        if (startX !in 0f..w || endX !in 0f..w || startY !in 0f..h || endY !in 0f..h) return false
        val path = Path().apply { moveTo(startX, startY); lineTo(endX, endY) }
        return dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 500)).build(), null, null)
    }

    fun global(action: String): Boolean {
        val globalAction = when (action) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings" -> GLOBAL_ACTION_QUICK_SETTINGS
            "lock" -> GLOBAL_ACTION_LOCK_SCREEN
            "screenshot" -> GLOBAL_ACTION_TAKE_SCREENSHOT
            "power" -> GLOBAL_ACTION_POWER_DIALOG
            else -> return false
        }
        return performGlobalAction(globalAction)
    }
}
