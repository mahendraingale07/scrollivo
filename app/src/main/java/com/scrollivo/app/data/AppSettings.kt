package com.scrollivo.app.data

import android.content.SharedPreferences
import com.scrollivo.app.domain.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class SettingsState(
    val onboardingDone: Boolean = false,
    val trackInstagram: Boolean = true,
    val trackYoutube: Boolean = true,
    val trackTiktok: Boolean = true,
    val trackSnapchat: Boolean = true,
    val trackFacebook: Boolean = true,
    val overlayEnabled: Boolean = true,
    val timeGoalEnabled: Boolean = true,
    val timeLimitMin: Int = 120,
    val countGoalEnabled: Boolean = false,
    val countGoal: Int = 150,
    val detectionLab: Boolean = false
) {
    fun isTracked(p: Platform) = when (p) {
        Platform.INSTAGRAM -> trackInstagram
        Platform.YOUTUBE -> trackYoutube
        Platform.TIKTOK -> trackTiktok
        Platform.SNAPCHAT -> trackSnapchat
        Platform.FACEBOOK -> trackFacebook
    }

    fun trackedPlatforms(): List<Platform> = Platform.entries.filter { isTracked(it) }
    fun enabledPackages(): Set<String> = trackedPlatforms().flatMap { it.packages }.toSet()
}

/** Small SharedPreferences-backed store exposed as a StateFlow. DataStore is a later candidate. */
class AppSettings(private val prefs: SharedPreferences) {
    private val _state = MutableStateFlow(read())
    val state: StateFlow<SettingsState> = _state

    fun update(block: (SettingsState) -> SettingsState) {
        val next = block(_state.value)
        write(next)
        _state.value = next
    }

    private fun read() = SettingsState(
        onboardingDone = prefs.getBoolean("onboarding_v2_done", false),
        trackInstagram = prefs.getBoolean("track_ig", true),
        trackYoutube = prefs.getBoolean("track_yt", true),
        trackTiktok = prefs.getBoolean("track_tt", true),
        trackSnapchat = prefs.getBoolean("track_sp", true),
        trackFacebook = prefs.getBoolean("track_fb", true),
        overlayEnabled = prefs.getBoolean("overlay_enabled", true),
        timeGoalEnabled = prefs.getBoolean("time_goal_enabled", true),
        timeLimitMin = prefs.getInt("time_limit_min", 120),
        countGoalEnabled = prefs.getBoolean("count_goal_enabled", false),
        countGoal = prefs.getInt("count_goal", 150),
        detectionLab = prefs.getBoolean("detection_lab", false)
    )

    private fun write(s: SettingsState) {
        prefs.edit()
            .putBoolean("onboarding_v2_done", s.onboardingDone)
            .putBoolean("track_ig", s.trackInstagram)
            .putBoolean("track_yt", s.trackYoutube)
            .putBoolean("track_tt", s.trackTiktok)
            .putBoolean("track_sp", s.trackSnapchat)
            .putBoolean("track_fb", s.trackFacebook)
            .putBoolean("overlay_enabled", s.overlayEnabled)
            .putBoolean("time_goal_enabled", s.timeGoalEnabled)
            .putInt("time_limit_min", s.timeLimitMin)
            .putBoolean("count_goal_enabled", s.countGoalEnabled)
            .putInt("count_goal", s.countGoal)
            .putBoolean("detection_lab", s.detectionLab)
            .apply()
    }
}
