package com.maar.shield

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * While protection is ON, bounces the user to Home if they open a Settings / uninstall screen showing
 * "MAAR Shield", a companion AI or adult game, or the install page for one.
 */
class GuardService : AccessibilityService() {
    private val watched = listOf("settings", "packageinstaller", "permissioncontroller")

    private val stores = setOf(
        "com.android.vending", "com.sec.android.app.samsungapps", "com.huawei.appmarket",
        "com.xiaomi.mipicks", "com.amazon.venezia", "com.aurora.store", "cm.aptoide.pt"
    )

    private fun appBlocked(pkg: String): Boolean {
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { "" }
        return ContentRules.blockedApp(pkg, label)
    }

    /** A screen offering "Install" that also names a blocked app or adult content. */
    private fun installPageBlocked(root: AccessibilityNodeInfo): Boolean {
        val texts = mutableListOf<String>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40) return
            n.text?.let { texts.add(it.toString()) }
            n.contentDescription?.let { texts.add(it.toString()) }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        return texts.any { it.trim().equals("install", ignoreCase = true) } &&
            texts.any { ContentRules.blockedStoreText(it) }
    }

    private fun bounce() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        Toast.makeText(this, "Blocked by MAAR Shield", Toast.LENGTH_SHORT).show()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || !Unlock.enabled(this)) return
        val p = e.packageName?.toString() ?: return
        if (p == packageName) return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && appBlocked(p)) { bounce(); return }
        if (p in stores || p.contains("packageinstaller")) {
            val page = rootInActiveWindow
            if (page != null && installPageBlocked(page)) { bounce(); return }
        }
        if (watched.none { p.contains(it) }) return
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
