package com.ibrahim.studyhard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class BlockAccessibilityService : AccessibilityService() {
    private var lastAt = 0L

    private val guarded = setOf(
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.packageinstaller"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (!Store.active(this)) return

        val locked = Store.locked(this)
        val blockSystem = Store.hard(this) && pkg in guarded
        if (pkg in locked || blockSystem) {
            val now = System.currentTimeMillis()
            if (now - lastAt < 400L) return
            lastAt = now
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    override fun onInterrupt() {}
}
