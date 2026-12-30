package com.bassouda.jarvis

import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

private typealias Node = AccessibilityNodeInfo

private fun distance(a: String, b: String): Int {
    var prev = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val cur = IntArray(b.length + 1); cur[0] = i
        for (j in 1..b.length) cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        prev = cur
    }
    return prev[b.length]
}

/** Meilleur élément visible : exact, début, contenu, puis mot proche (jamais pour une action sensible). */
private fun JarvisAccessibilityService.findSmart(wanted: String): Node? {
    val w = LocalBrain.normalize(wanted)
    var best: Node? = null
    var score = 0
    fun walk(n: Node?, depth: Int) {
        if (n == null || depth > 30) return
        val label = LocalBrain.normalize((n.text ?: n.contentDescription ?: "").toString())
        val risky = Regex("supprim|pay|achet|envoy").containsMatchIn(label)
        val s = when {
            label.isBlank() || !n.isVisibleToUser -> 0
            label == w -> 4
            label.startsWith(w) -> 3
            w.length >= 3 && label.contains(w) -> 2
            !risky && w.length >= 5 && distance(label, w) <= 2 -> 1
            else -> 0
        }
        if (s > score) { score = s; best = n }
        for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
    }
    walk(rootInActiveWindow, 0)
    return best
}

private fun Node.clickable(long: Boolean): Node? {
    var x: Node? = this
    while (x != null && !(if (long) x.isLongClickable else x.isClickable)) x = x.parent
    return x
}

fun JarvisAccessibilityService.smartClick(text: String, long: Boolean = false): Boolean =
    findSmart(text)?.clickable(long)?.performAction(if (long) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK) == true

fun JarvisAccessibilityService.doubleTapText(text: String): Boolean {
    val r = Rect()
    (findSmart(text) ?: return false).getBoundsInScreen(r)
    val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
    return dispatchGesture(GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
        .addStroke(GestureDescription.StrokeDescription(path, 160, 60)).build(), null, null)
}

fun JarvisAccessibilityService.scrollTo(text: String): Boolean {
    repeat(8) {
        if (findSmart(text) != null) return true
        if (!scroll(true)) return false
        Thread.sleep(600)
    }
    return findSmart(text) != null
}

fun JarvisAccessibilityService.clearText(): Boolean {
    val f = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    val b = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "") }
    return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)
}

fun JarvisAccessibilityService.pressEnter(): Boolean {
    if (Build.VERSION.SDK_INT < 30) return false
    val f = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    return f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
}
