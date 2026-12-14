package com.reelscounter.app

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReelsPrefs {
    private const val PREF_NAME = "reels_counter_prefs"
    private const val KEY_LAST_DATE = "last_date"
    private const val KEY_REELS_COUNT = "reels_count"
    private const val KEY_SHORTS_COUNT = "shorts_count"
    private const val KEY_WATCHED_SECONDS = "watched_seconds"
    private const val KEY_LIMIT_MINUTES = "limit_minutes"
    private const val KEY_TIMER_ENABLED = "timer_enabled"
    private const val KEY_LIVE_OVERLAY = "live_overlay"

    fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    private fun todayString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun ensureToday(context: Context) {
        val p = prefs(context)
        val today = todayString()
        if (p.getString(KEY_LAST_DATE, "") != today) {
            p.edit()
                .putString(KEY_LAST_DATE, today)
                .putInt(KEY_REELS_COUNT, 0)
                .putInt(KEY_SHORTS_COUNT, 0)
                .putInt(KEY_WATCHED_SECONDS, 0)
                .apply()
        }
    }

    fun getReelsCount(context: Context): Int {
        ensureToday(context)
        return prefs(context).getInt(KEY_REELS_COUNT, 0)
    }

    fun getShortsCount(context: Context): Int {
        ensureToday(context)
        return prefs(context).getInt(KEY_SHORTS_COUNT, 0)
    }

    fun getTotalCount(context: Context): Int {
        return getReelsCount(context) + getShortsCount(context)
    }

    fun incrementReels(context: Context) {
        ensureToday(context)
        val p = prefs(context)
        p.edit().putInt(KEY_REELS_COUNT, p.getInt(KEY_REELS_COUNT, 0) + 1).apply()
    }

    fun incrementShorts(context: Context) {
        ensureToday(context)
        val p = prefs(context)
        p.edit().putInt(KEY_SHORTS_COUNT, p.getInt(KEY_SHORTS_COUNT, 0) + 1).apply()
    }

    fun getWatchedSeconds(context: Context): Int {
        ensureToday(context)
        return prefs(context).getInt(KEY_WATCHED_SECONDS, 0)
    }

    fun addWatchedSecond(context: Context) {
        ensureToday(context)
        val p = prefs(context)
        p.edit().putInt(KEY_WATCHED_SECONDS, p.getInt(KEY_WATCHED_SECONDS, 0) + 1).apply()
    }

    fun getLimitMinutes(context: Context): Int {
        return prefs(context).getInt(KEY_LIMIT_MINUTES, 15)
    }

    fun setLimitMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_LIMIT_MINUTES, minutes.coerceAtLeast(1)).apply()
    }

    fun isTimerEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_TIMER_ENABLED, true)
    }

    fun setTimerEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TIMER_ENABLED, enabled).apply()
    }

    fun isLiveOverlayEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_LIVE_OVERLAY, true)
    }

    fun setLiveOverlayEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LIVE_OVERLAY, enabled).apply()
    }

    fun isLimitReached(context: Context): Boolean {
        if (!isTimerEnabled(context)) return false
        return getWatchedSeconds(context) >= getLimitMinutes(context) * 60
    }

    fun resetToday(context: Context) {
        prefs(context).edit()
            .putString(KEY_LAST_DATE, todayString())
            .putInt(KEY_REELS_COUNT, 0)
            .putInt(KEY_SHORTS_COUNT, 0)
            .putInt(KEY_WATCHED_SECONDS, 0)
            .apply()
    }

    fun formatTime(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
