package com.maar.shield

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** While protection is ON, bounces the user to Home if they open a Settings / uninstall screen showing "MAAR Shield". */
class GuardService : AccessibilityService() {
    private val watched = listOf("settings", "packageinstaller", "permissioncontroller")

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || !Unlock.enabled(this)) return
        val p = e.packageName?.toString() ?: return
        if (p == packageName || watched.none { p.contains(it) }) return
        val root = rootInActiveWindow ?: return
        if (!has(root, "MAAR Shield", 0)) return
        // "Lock it down" grace only opens VPN screens, never uninstall / admin / guard screens
        val vpnOnly = System.currentTimeMillis() < Unlock.graceUntil(this) && has(root, "VPN", 0) &&
            !p.contains("packageinstaller") &&
            listOf("uninstall", "deactivate", "force stop", "device admin", "guard").none { has(root, it, 0) }
        if (!vpnOnly) performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun has(n: AccessibilityNodeInfo?, word: String, depth: Int): Boolean {
        if (n == null || depth > 30) return false
        val t = n.text?.toString()
        if (t != null && t.contains(word, ignoreCase = true)) return true
        for (i in 0 until n.childCount) if (has(n.getChild(i), word, depth + 1)) return true
        return false
    }

    override fun onInterrupt() {}
}
