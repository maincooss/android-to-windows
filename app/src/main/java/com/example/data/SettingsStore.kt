package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("lanpad_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<RemoteSettings> = _settings.asStateFlow()

    private fun readSettings(): RemoteSettings {
        val protocolName = prefs.getString("protocol_mode", ProtocolMode.HYBRID.name)
        val themeName = prefs.getString("theme_mode", ThemeMode.DARK.name)
        return RemoteSettings(
            activeHostId = prefs.getLong("active_host_id", 0L),
            protocolMode = ProtocolMode.entries.firstOrNull { it.name == protocolName } ?: ProtocolMode.HYBRID,
            cursorSensitivity = prefs.getFloat("cursor_sens", 1.6f),
            scrollSensitivity = prefs.getFloat("scroll_sens", 1.2f),
            zoomSensitivity = prefs.getFloat("zoom_sens", 1.0f),
            cursorAcceleration = prefs.getBoolean("cursor_accel", true),
            naturalScroll = prefs.getBoolean("natural_scroll", true),
            hapticsEnabled = prefs.getBoolean("haptics", true),
            keepScreenOn = prefs.getBoolean("keep_awake", true),
            showScrollStrip = prefs.getBoolean("scroll_strip", true),
            themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.DARK
        )
    }

    fun update(transform: (RemoteSettings) -> RemoteSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putLong("active_host_id", next.activeHostId)
            .putString("protocol_mode", next.protocolMode.name)
            .putFloat("cursor_sens", next.cursorSensitivity)
            .putFloat("scroll_sens", next.scrollSensitivity)
            .putFloat("zoom_sens", next.zoomSensitivity)
            .putBoolean("cursor_accel", next.cursorAcceleration)
            .putBoolean("natural_scroll", next.naturalScroll)
            .putBoolean("haptics", next.hapticsEnabled)
            .putBoolean("keep_awake", next.keepScreenOn)
            .putBoolean("scroll_strip", next.showScrollStrip)
            .putString("theme_mode", next.themeMode.name)
            .apply()
    }
}
