package com.example.autostarter

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class DialogDismisser : AccessibilityService() {

    private val denyWords = listOf(
        "don't allow", "don’t allow", "dont allow", "deny", "not allow",
        "मना करें", "अनुमति न दें", "अस्वीकार"
    )
    private val denyIds = listOf(
        "com.google.android.permissioncontroller:id/permission_deny_button",
        "com.android.permissioncontroller:id/permission_deny_button",
        "com.lbe.security.miui:id/permission_deny_button"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        val target = prefs.getString("target", null) ?: return
        if (!prefs.getBoolean("block", true)) return
        val root = rootInActiveWindow ?: return

        val label = try {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(target, 0)
            ).toString().lowercase()
        } catch (e: Exception) {
            return
        }

        val sb = StringBuilder()
        collect(root, sb)
        val all = sb.toString().lowercase()
        val about = all.contains("notif") || all.contains("सूचन")
        if (!all.contains(label) || !about) return

        for (id in denyIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            if (!nodes.isNullOrEmpty()) {
                click(nodes[0])
                return
            }
        }
        clickByText(root)
    }

    private fun collect(n: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (n == null) return
        n.text?.let { sb.append(it).append(' ') }
        for (i in 0 until n.childCount) collect(n.getChild(i), sb)
    }

    private fun clickByText(n: AccessibilityNodeInfo?): Boolean {
        if (n == null) return false
        val t = n.text?.toString()?.lowercase()
        if (t != null && denyWords.any { t.contains(it) }) {
            if (click(n)) return true
        }
        for (i in 0 until n.childCount) {
            if (clickByText(n.getChild(i))) return true
        }
        return false
    }

    private fun click(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null && !n.isClickable) n = n.parent
        return n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    override fun onInterrupt() {}
}
