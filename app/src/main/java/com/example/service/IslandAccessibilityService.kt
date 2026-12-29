package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.example.data.IslandStateHub

/**
 * Optional AccessibilityService enabling global actions (screenshot shortcut, shade expand)
 * triggered from pill gestures without intercepting or blocking normal status bar touches.
 */
class IslandAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        IslandStateHub.performScreenshot = {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally lightweight: no window scraping, minimal battery footprint.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            IslandStateHub.performScreenshot = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: IslandAccessibilityService? = null
            private set

        fun triggerScreenshot(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) ?: false
    }
}
