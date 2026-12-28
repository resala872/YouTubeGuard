package com.youtubeguard.app

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

class YouTubeMonitorService : AccessibilityService() {

    private lateinit var prefs: GuardPreferences
    private var lastDetectedChannel: String? = null
    private var lastDetectionTimeMs: Long = 0L
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = GuardPreferences(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val rootNode = rootInActiveWindow ?: return

        val channelName = extractChannelName(rootNode)
        if (!channelName.isNullOrBlank()) {
            val now = System.currentTimeMillis()
            // Debounce repeated events for the same channel within 4 seconds
            if (channelName.equals(lastDetectedChannel, ignoreCase = true) &&
                now - lastDetectionTimeMs < 4000L
            ) {
                return
            }
            lastDetectedChannel = channelName
            lastDetectionTimeMs = now

            val shouldBlock = prefs.shouldBlockChannel(channelName)
            prefs.logChannelWatch(channelName, wasBlocked = shouldBlock)

            if (shouldBlock) {
                mainHandler.post {
                    Toast.makeText(
                        applicationContext,
                        "تم حظر القناة: $channelName",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    /**
     * Searches the YouTube accessibility node tree for common channel title view IDs
     * or fallback heuristics.
     */
    private fun extractChannelName(root: AccessibilityNodeInfo): String? {
        val candidateIds = listOf(
            "com.google.android.youtube:id/channel_name",
            "com.google.android.youtube:id/owner_name",
            "com.google.android.youtube:id/title"
        )
        for (viewId in candidateIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            if (!nodes.isNullOrEmpty()) {
                for (node in nodes) {
                    val text = node.text?.toString()?.trim()
                    if (!text.isNullOrEmpty() && text.length in 2..60) {
                        return text
                    }
                }
            }
        }
        return null
    }
}
