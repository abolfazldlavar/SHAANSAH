package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "shaansah_settings")

enum class GraphicsQuality(val id: String, val labelFa: String) {
    LOW("low", "اقتصادی"),
    MEDIUM("medium", "متعادل"),
    HIGH("high", "بالا"),
    ULTRA("ultra", "فوق‌العاده");

    companion object {
        fun fromId(id: String): GraphicsQuality = entries.firstOrNull { it.id == id } ?: HIGH
    }
}

data class GameSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.70f,
    val showJoystick: Boolean = true,
    val cameraSpeed: Float = 1.0f,
    val graphicsQuality: String = GraphicsQuality.HIGH.id,
    val language: String = "fa"
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val SHOW_JOYSTICK = booleanPreferencesKey("show_joystick")
        val CAMERA_SPEED = floatPreferencesKey("camera_speed")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val LANGUAGE = stringPreferencesKey("language")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.70f,
            showJoystick = prefs[Keys.SHOW_JOYSTICK] ?: true,
            cameraSpeed = prefs[Keys.CAMERA_SPEED] ?: 1.0f,
            graphicsQuality = prefs[Keys.GRAPHICS_QUALITY] ?: GraphicsQuality.HIGH.id,
            language = prefs[Keys.LANGUAGE] ?: "fa"
        )
    }

    suspend fun update(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
                sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
                musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
                sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.70f,
                showJoystick = prefs[Keys.SHOW_JOYSTICK] ?: true,
                cameraSpeed = prefs[Keys.CAMERA_SPEED] ?: 1.0f,
                graphicsQuality = prefs[Keys.GRAPHICS_QUALITY] ?: GraphicsQuality.HIGH.id,
                language = prefs[Keys.LANGUAGE] ?: "fa"
            )
            val next = transform(current)
            prefs[Keys.MUSIC_ENABLED] = next.musicEnabled
            prefs[Keys.SFX_ENABLED] = next.sfxEnabled
            prefs[Keys.MUSIC_VOLUME] = next.musicVolume
            prefs[Keys.SFX_VOLUME] = next.sfxVolume
            prefs[Keys.SHOW_JOYSTICK] = next.showJoystick
            prefs[Keys.CAMERA_SPEED] = next.cameraSpeed
            prefs[Keys.GRAPHICS_QUALITY] = next.graphicsQuality
            prefs[Keys.LANGUAGE] = next.language
        }
    }
}
