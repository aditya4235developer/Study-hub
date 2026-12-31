package com.focusshield.studyhub

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class FocusShieldAccessibilityService : AccessibilityService() {
    private var lastActionAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val prefs = getSharedPreferences("focusshield", MODE_PRIVATE)
        if (!prefs.getBoolean("session_active", false) && !prefs.getBoolean("routine_active", false)) return

        val packageName = event.packageName?.toString() ?: return
        val blockedApps = prefs.getStringSet("blocked_apps", DEFAULT_BLOCKED_APPS)?.toSet()
            ?: DEFAULT_BLOCKED_APPS
        val now = System.currentTimeMillis()
        if (now - lastActionAt < 900) return

        if (packageName == YOUTUBE_PACKAGE) {
            if (prefs.getBoolean("block_yt_shorts", true) && isShortsNode(event.source, event.eventType)) {
                lastActionAt = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                StudyPersistence.incrementDistractions(this)
            }
            return
        }

        if (packageName == INSTAGRAM_PACKAGE) {
            if (prefs.getBoolean("block_instagram_reels", true) && isReelsNode(event.source)) {
                lastActionAt = now
                performGlobalAction(GLOBAL_ACTION_HOME)
                StudyPersistence.incrementDistractions(this)
                return
            }
        }

        if (packageName in blockedApps) {
            lastActionAt = now
            performGlobalAction(GLOBAL_ACTION_HOME)
            StudyPersistence.incrementDistractions(this)
        }
    }

    private fun isShortsNode(root: AccessibilityNodeInfo?, eventType: Int): Boolean {
        if (root?.contentDescription?.toString()?.trim()?.equals("Shorts", ignoreCase = true) == true &&
            (eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED ||
                eventType == AccessibilityEvent.TYPE_VIEW_SELECTED)
        ) return true
        if (hasIdFragment(root, "shorts_player", "shorts_view")) return true
        if (hasIdFragment(root, "search_edit_text", "search_results", "watch_player", "player_view")) return false
        return hasIdFragment(root, "reel_recycler")
    }

    private fun isReelsNode(root: AccessibilityNodeInfo?): Boolean =
        findNode(root) { node ->
            val id = node.viewIdResourceName.orEmpty().lowercase()
            val description = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            id.contains("reels_viewer") || id.contains("clips_viewer") ||
                description == "reels" || description.startsWith("reels ")
        }

    private fun findNode(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        node ?: return false
        if (predicate(node)) return true
        for (index in 0 until node.childCount) {
            if (findNode(node.getChild(index), predicate)) return true
        }
        return false
    }

    private fun hasIdFragment(root: AccessibilityNodeInfo?, vararg fragments: String): Boolean =
        findNode(root) { node ->
            val id = node.viewIdResourceName.orEmpty().lowercase()
            fragments.any { id.contains(it) }
        }

    override fun onInterrupt() = Unit

    companion object {
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private val DEFAULT_BLOCKED_APPS = setOf(
            "com.instagram.android",
            "com.facebook.katana",
            "com.snapchat.android",
            "com.zhiliaoapp.musically"
        )
    }
}
