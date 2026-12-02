package com.personal.jarvis.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional Accessibility helper that enables:
 * 1. Hands-free WhatsApp Send button auto-tap after SendWhatsAppSkill opens chat.
 * 2. Voice-triggered screenshots.
 */
class JarvisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        if (System.currentTimeMillis() > autoSendArmedUntil) return

        val root = rootInActiveWindow ?: return
        val sendNode = findSendButton(root)
        if (sendNode != null && sendNode.isClickable && sendNode.isEnabled) {
            autoSendArmedUntil = 0L
            sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    private fun findSendButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val byId = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
            .firstOrNull { it.isVisibleToUser && it.isClickable }
        if (byId != null) return byId

        val byBizId = root.findAccessibilityNodeInfosByViewId("com.whatsapp.w4b:id/send")
            .firstOrNull { it.isVisibleToUser && it.isClickable }
        if (byBizId != null) return byBizId

        // Fallback by content description "Send"
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val desc = node.contentDescription?.toString()?.trim()
            if (desc.equals("Send", ignoreCase = true) && node.isClickable && node.isVisibleToUser) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    companion object {
        @Volatile
        private var instance: JarvisAccessibilityService? = null

        @Volatile
        private var autoSendArmedUntil: Long = 0L

        fun isRunning(): Boolean = instance != null

        fun armWhatsAppAutoSend(windowMs: Long = 12_000L) {
            autoSendArmedUntil = System.currentTimeMillis() + windowMs
        }

        fun requestScreenshot(): Boolean {
            val service = instance ?: return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            return service.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
    }
}
