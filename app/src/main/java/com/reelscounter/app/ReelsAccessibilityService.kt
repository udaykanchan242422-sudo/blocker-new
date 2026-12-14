package com.reelscounter.app

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.TextView

class ReelsAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null

    private var liveOverlayView: View? = null
    private var liveOverlayParams: WindowManager.LayoutParams? = null
    private var blockedOverlayView: View? = null

    private var currentMode: Mode = Mode.NONE
    private var lastCountTimestamp: Long = 0L

    private enum class Mode {
        NONE, INSTAGRAM_REELS, YOUTUBE_SHORTS
    }

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (currentMode != Mode.NONE) {
                if (ReelsPrefs.isLimitReached(this@ReelsAccessibilityService)) {
                    hideLiveOverlay()
                    showBlockedOverlay()
                } else {
                    ReelsPrefs.addWatchedSecond(this@ReelsAccessibilityService)
                    updateLiveOverlayText()
                    if (ReelsPrefs.isLimitReached(this@ReelsAccessibilityService)) {
                        hideLiveOverlay()
                        showBlockedOverlay()
                    }
                }
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        handler.removeCallbacks(timerRunnable)
        handler.postDelayed(timerRunnable, 1000L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        // Ignore events from our own overlays/app or system UI notification shade
        if (pkg == packageName || pkg == "com.android.systemui") return

        val detectedMode = when (pkg) {
            "com.instagram.android" -> if (isInstagramReelsScreen()) Mode.INSTAGRAM_REELS else Mode.NONE
            "com.google.android.youtube" -> if (isYouTubeShortsScreen()) Mode.YOUTUBE_SHORTS else Mode.NONE
            else -> Mode.NONE
        }

        val previousMode = currentMode
        currentMode = detectedMode

        if (currentMode == Mode.NONE) {
            hideLiveOverlay()
            hideBlockedOverlay()
            return
        }

        // If timer limit reached, immediately block
        if (ReelsPrefs.isLimitReached(this)) {
            hideLiveOverlay()
            showBlockedOverlay()
            return
        } else {
            hideBlockedOverlay()
        }

        // Count first entry or each swipe/scroll with debounce
        val now = System.currentTimeMillis()
        val enteredFresh = previousMode != currentMode
        val scrolledItem = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED

        if ((enteredFresh || scrolledItem) && (now - lastCountTimestamp >= 1800L)) {
            lastCountTimestamp = now
            if (currentMode == Mode.INSTAGRAM_REELS) {
                ReelsPrefs.incrementReels(this)
            } else if (currentMode == Mode.YOUTUBE_SHORTS) {
                ReelsPrefs.incrementShorts(this)
            }
        }

        if (ReelsPrefs.isLiveOverlayEnabled(this)) {
            showOrUpdateLiveOverlay()
        } else {
            hideLiveOverlay()
        }
    }

    override fun onInterrupt() {
        hideLiveOverlay()
        hideBlockedOverlay()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(timerRunnable)
        hideLiveOverlay()
        hideBlockedOverlay()
    }

    private fun isInstagramReelsScreen(): Boolean {
        val root = rootInActiveWindow ?: return false
        return scanNodeTree(root, 0, intArrayOf(0)) { node ->
            val id = node.viewIdResourceName?.lowercase() ?: ""
            id.contains("clips_viewer") ||
                id.contains("clips_video_container") ||
                id.contains("clips_ufi") ||
                id.contains("reel_viewer_root")
        }
    }

    private fun isYouTubeShortsScreen(): Boolean {
        val root = rootInActiveWindow ?: return false
        return scanNodeTree(root, 0, intArrayOf(0)) { node ->
            val id = node.viewIdResourceName?.lowercase() ?: ""
            id.contains("reel_recycler") ||
                id.contains("reel_watch_player") ||
                id.contains("reel_player_page_container") ||
                id.contains("shorts_player")
        }
    }

    private fun scanNodeTree(
        node: AccessibilityNodeInfo?,
        depth: Int,
        visited: IntArray,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        if (node == null || depth > 14 || visited[0] > 180) return false
        visited[0]++
        if (predicate(node)) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val matched = scanNodeTree(child, depth + 1, visited, predicate)
            if (matched) return true
        }
        return false
    }

    private fun showOrUpdateLiveOverlay() {
        if (!Settings.canDrawOverlays(this)) return

        if (liveOverlayView == null) {
            try {
                val themedContext = ContextThemeWrapper(this, R.style.Theme_ReelsCounter)
                val view = LayoutInflater.from(themedContext).inflate(R.layout.overlay_live_counter, null)

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 32
                    y = 140
                }

                setupDrag(view, params)
                windowManager?.addView(view, params)
                liveOverlayView = view
                liveOverlayParams = params
            } catch (_: Exception) {
                return
            }
        }
        updateLiveOverlayText()
    }

    private fun updateLiveOverlayText() {
        val view = liveOverlayView ?: return
        val tv = view.findViewById<TextView>(R.id.tvFloatingText) ?: return
        val total = ReelsPrefs.getTotalCount(this)
        val watched = ReelsPrefs.formatTime(ReelsPrefs.getWatchedSeconds(this))
        val limit = ReelsPrefs.formatTime(ReelsPrefs.getLimitMinutes(this) * 60)
        tv.text = if (ReelsPrefs.isTimerEnabled(this)) {
            "Today: $total | $watched / $limit"
        } else {
            "Today: $total | $watched"
        }
    }

    private fun setupDrag(view: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    try {
                        windowManager?.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun hideLiveOverlay() {
        liveOverlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        liveOverlayView = null
        liveOverlayParams = null
    }

    private fun showBlockedOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            return
        }
        if (blockedOverlayView != null) return

        try {
            val themedContext = ContextThemeWrapper(this, R.style.Theme_ReelsCounter)
            val view = LayoutInflater.from(themedContext).inflate(R.layout.overlay_blocked, null)

            val tvStats = view.findViewById<TextView>(R.id.tvBlockedStats)
            val total = ReelsPrefs.getTotalCount(this)
            val limitMin = ReelsPrefs.getLimitMinutes(this)
            tvStats.text = "Today Watched: $total Reels/Shorts ($limitMin min limit)"

            val btnExit = view.findViewById<Button>(R.id.btnExitBlocked)
            btnExit.setOnClickListener {
                hideBlockedOverlay()
                currentMode = Mode.NONE
                performGlobalAction(GLOBAL_ACTION_HOME)
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            windowManager?.addView(view, params)
            blockedOverlayView = view
        } catch (_: Exception) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun hideBlockedOverlay() {
        blockedOverlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        blockedOverlayView = null
    }
}
