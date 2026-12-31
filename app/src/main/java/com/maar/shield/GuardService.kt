package com.maar.shield

import android.accessibilityservice.AccessibilityService
import android.content.pm.ApplicationInfo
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
        val system = try {
            packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
        } catch (_: Exception) { false }
        return ContentRules.blockedApp(pkg, label) || (!system && ContentRules.vpn(label))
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
            texts.any { ContentRules.blockedStoreText(it) || ContentRules.vpn(it) }
    }

    private val searchApps = setOf(
        "com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.microsoft.emmx",
        "com.brave.browser", "com.opera.browser", "com.opera.mini.native", "com.duckduckgo.mobile.android",
        "com.vivaldi.browser", "com.mi.globalbrowser", "com.google.android.googlequicksearchbox"
    )
    private var lastBack = 0L

    /** True if a search box or address bar holds a VPN search. Page text is ignored. */
    private fun vpnSearch(n: AccessibilityNodeInfo?, depth: Int): Boolean {
        if (n == null || depth > 40) return false
        val id = n.viewIdResourceName?.lowercase() ?: ""
        val box = n.isEditable || listOf("url_bar", "search", "address", "omnibox").any { id.contains(it) }
        if (box && ContentRules.vpn(n.text?.toString() ?: "")) return true
        for (i in 0 until n.childCount) if (vpnSearch(n.getChild(i), depth + 1)) return true
        return false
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
        if ((p in searchApps || p in stores) && vpnSearch(rootInActiveWindow, 0)) {
            // Back, not Home, so the browser does not stay stuck on the search
            val now = System.currentTimeMillis()
            if (now - lastBack > 1000) {
                lastBack = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                Toast.makeText(this, "VPN searches are blocked", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (p in stores || p.contains("packageinstaller")) {
            val page = rootInActiveWindow
            if (page != null && installPageBlocked(page)) { bounce(); return }
        }
        if (watched.none { p.contains(it) }) return
        val root = rootInActiveWindow ?: return
        if (!has(root, "MAAR Shield", 0)) return
        // Let updates through. Android only accepts one signed with the same key and no older version.
        if (p.contains("packageinstaller") &&
            listOf("uninstall", "delete", "remove").none { has(root, it, 0) } &&
            listOf("install", "updat").any { has(root, it, 0) }) return
        // "Lock it down" grace only opens VPN screens, never uninstall / admin / guard screens
        // Setup access ends the moment both switches are on; after that only the passwords open it
        val now = System.currentTimeMillis()
        val allowed = now < Unlock.unlockUntil(this) ||
            (now < Unlock.setupUntil(this) && !BlockerVpnService.locked())
        val vpnOnly = allowed && has(root, "VPN", 0) &&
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
