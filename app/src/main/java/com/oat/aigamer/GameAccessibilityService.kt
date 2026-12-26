package com.oat.aigamer

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class GameAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var active: GameAccessibilityService? = null
        fun tap(x: Float, y: Float, duration: Long = 90L): Boolean = active?.gesture(x, y, x, y, duration) ?: false
        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long): Boolean =
            active?.gesture(x1, y1, x2, y2, duration) ?: false
    }
    override fun onServiceConnected() { super.onServiceConnected(); active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }
    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long): Boolean {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val desc = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceIn(40, 5000)))
            .build()
        return dispatchGesture(desc, null, Handler(Looper.getMainLooper()))
    }
}
