package com.example.contentwatchtimetracker

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class SwipeAccessibilityService : AccessibilityService() {

    private var lastCheck = 0L
    private val lastCounted = HashMap<String, Long>()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg != INSTAGRAM && pkg != YOUTUBE) return

        val now = System.currentTimeMillis()
        if (now - (lastCounted[pkg] ?: 0L) < MIN_SWIPE_GAP_MS) return
        if (now - lastCheck < CHECK_THROTTLE_MS) return
        lastCheck = now

        val root = rootInActiveWindow ?: return
        val keywords = if (pkg == INSTAGRAM) INSTAGRAM_KEYS else YOUTUBE_KEYS
        val candidates = ArrayList<String>()
        val found = search(root, keywords, candidates, intArrayOf(0))

        if (found) {
            lastCounted[pkg] = now
            SwipeStore.get(this).insert(pkg, now)
            Log.d(TAG, "Counted swipe in $pkg")
        } else if (candidates.isNotEmpty()) {
            Log.d(TAG, "No match in $pkg. Ids seen: $candidates")
        }
    }

    private fun search(
        node: AccessibilityNodeInfo?,
        keywords: List<String>,
        candidates: MutableList<String>,
        visited: IntArray
    ): Boolean {
        if (node == null || visited[0] > MAX_NODES) return false
        visited[0]++

        val id = node.viewIdResourceName
        if (id != null) {
            val lower = id.lowercase()
            if (keywords.any { lower.contains(it) }) return true
            if (candidates.size < 15 &&
                (lower.contains("reel") || lower.contains("clip") || lower.contains("short"))
            ) {
                candidates.add(id)
            }
        }
        for (i in 0 until node.childCount) {
            if (search(node.getChild(i), keywords, candidates, visited)) return true
        }
        return false
    }

    override fun onInterrupt() {}

    companion object {
        private const val TAG = "SwipeTracker"
        private const val INSTAGRAM = "com.instagram.android"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val MIN_SWIPE_GAP_MS = 1500L
        private const val CHECK_THROTTLE_MS = 300L
        private const val MAX_NODES = 400
        private val INSTAGRAM_KEYS = listOf("clips_viewer")
        private val YOUTUBE_KEYS = listOf("reel_recycler", "reel_player", "reel_watch")
    }
}