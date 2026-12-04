package com.arbabtalha.chroniq.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ChroniqAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var armedUntilMillis: Long = 0L

        fun armAutoSend() {
            armedUntilMillis = System.currentTimeMillis() + 15_000L
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (System.currentTimeMillis() > armedUntilMillis) return
        val root = rootInActiveWindow ?: return

        val sendNodes = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
            .ifEmpty { root.findAccessibilityNodeInfosByViewId("com.whatsapp.w4b:id/send") }

        for (node in sendNodes) {
            if (node.isClickable && node.isEnabled) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                armedUntilMillis = 0L
                break
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }
}
