package com.reelscounter.app

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvTotalCount: TextView
    private lateinit var tvReelsCount: TextView
    private lateinit var tvShortsCount: TextView
    private lateinit var tvTimerProgress: TextView
    private lateinit var tvBlockStatus: TextView
    private lateinit var etLimitMinutes: EditText
    private lateinit var btnSaveTimer: Button
    private lateinit var switchTimerEnabled: Switch
    private lateinit var switchLiveOverlay: Switch
    private lateinit var tvOverlayStatus: TextView
    private lateinit var btnOverlayPermission: Button
    private lateinit var tvAccessibilityStatus: TextView
    private lateinit var btnAccessibilityPermission: Button
    private lateinit var btnResetToday: Button

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread { refreshUI() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvTotalCount = findViewById(R.id.tvTotalCount)
        tvReelsCount = findViewById(R.id.tvReelsCount)
        tvShortsCount = findViewById(R.id.tvShortsCount)
        tvTimerProgress = findViewById(R.id.tvTimerProgress)
        tvBlockStatus = findViewById(R.id.tvBlockStatus)
        etLimitMinutes = findViewById(R.id.etLimitMinutes)
        btnSaveTimer = findViewById(R.id.btnSaveTimer)
        switchTimerEnabled = findViewById(R.id.switchTimerEnabled)
        switchLiveOverlay = findViewById(R.id.switchLiveOverlay)
        tvOverlayStatus = findViewById(R.id.tvOverlayStatus)
        btnOverlayPermission = findViewById(R.id.btnOverlayPermission)
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus)
        btnAccessibilityPermission = findViewById(R.id.btnAccessibilityPermission)
        btnResetToday = findViewById(R.id.btnResetToday)

        etLimitMinutes.setText(ReelsPrefs.getLimitMinutes(this).toString())

        btnSaveTimer.setOnClickListener {
            val mins = etLimitMinutes.text.toString().trim().toIntOrNull()
            if (mins == null || mins < 1) {
                Toast.makeText(this, "1 minute ya usse zyada enter karein", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            ReelsPrefs.setLimitMinutes(this, mins)
            Toast.makeText(this, "Daily timer $mins min set ho gaya", Toast.LENGTH_SHORT).show()
            refreshUI()
        }

        switchTimerEnabled.setOnCheckedChangeListener { _, isChecked ->
            ReelsPrefs.setTimerEnabled(this, isChecked)
            refreshUI()
        }

        switchLiveOverlay.setOnCheckedChangeListener { _, isChecked ->
            ReelsPrefs.setLiveOverlayEnabled(this, isChecked)
            refreshUI()
        }

        btnOverlayPermission.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnAccessibilityPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnResetToday.setOnClickListener {
            ReelsPrefs.resetToday(this)
            Toast.makeText(this, "Aaj ka count aur timer reset ho gaya", Toast.LENGTH_SHORT).show()
            refreshUI()
        }
    }

    override fun onResume() {
        super.onResume()
        ReelsPrefs.prefs(this).registerOnSharedPreferenceChangeListener(prefListener)
        refreshUI()
    }

    override fun onPause() {
        super.onPause()
        ReelsPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefListener)
    }

    private fun refreshUI() {
        val reels = ReelsPrefs.getReelsCount(this)
        val shorts = ReelsPrefs.getShortsCount(this)
        val total = reels + shorts
        val watchedSec = ReelsPrefs.getWatchedSeconds(this)
        val limitMin = ReelsPrefs.getLimitMinutes(this)

        tvTotalCount.text = total.toString()
        tvReelsCount.text = "Reels: $reels"
        tvShortsCount.text = "Shorts: $shorts"
        tvTimerProgress.text = "Watch Time: ${ReelsPrefs.formatTime(watchedSec)} / ${ReelsPrefs.formatTime(limitMin * 60)}"

        if (ReelsPrefs.isLimitReached(this)) {
            tvBlockStatus.text = "Status: Reels / Shorts BLOCKED"
            tvBlockStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red))
        } else {
            tvBlockStatus.text = "Status: Tracking Active"
            tvBlockStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
        }

        if (switchTimerEnabled.isChecked != ReelsPrefs.isTimerEnabled(this)) {
            switchTimerEnabled.isChecked = ReelsPrefs.isTimerEnabled(this)
        }
        if (switchLiveOverlay.isChecked != ReelsPrefs.isLiveOverlayEnabled(this)) {
            switchLiveOverlay.isChecked = ReelsPrefs.isLiveOverlayEnabled(this)
        }

        val hasOverlay = Settings.canDrawOverlays(this)
        tvOverlayStatus.text = if (hasOverlay) "1. Display Over Other Apps: ON" else "1. Display Over Other Apps: OFF"
        tvOverlayStatus.setTextColor(
            ContextCompat.getColor(this, if (hasOverlay) R.color.accent_green else R.color.accent_red)
        )

        val hasAccessibility = isAccessibilityServiceEnabled()
        tvAccessibilityStatus.text = if (hasAccessibility) "2. Accessibility Service: ON" else "2. Accessibility Service: OFF"
        tvAccessibilityStatus.setTextColor(
            ContextCompat.getColor(this, if (hasAccessibility) R.color.accent_green else R.color.accent_red)
        )
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedService = "$packageName/${ReelsAccessibilityService::class.java.name}"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentName = splitter.next()
            if (componentName.equals(expectedService, ignoreCase = true)) {
                return true
            }
        }
        return false
    }
}
