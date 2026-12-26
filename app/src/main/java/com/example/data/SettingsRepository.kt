package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "shaansah_settings")

data class GameSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.70f,
    val showJoystick: Boolean = true,
    val cameraSpeed: Float = 1.0f
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val SHOW_JOYSTICK = booleanPreferencesKey("show_joystick")
        val CAMERA_SPEED = floatPreferencesKey("camera_speed")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.70f,
            showJoystick = prefs[Keys.SHOW_JOYSTICK] ?: true,
            cameraSpeed = prefs[Keys.CAMERA_SPEED] ?: 1.0f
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
                cameraSpeed = prefs[Keys.CAMERA_SPEED] ?: 1.0f
            )
            val next = transform(current)
            prefs[Keys.MUSIC_ENABLED] = next.musicEnabled
            prefs[Keys.SFX_ENABLED] = next.sfxEnabled
            prefs[Keys.MUSIC_VOLUME] = next.musicVolume
            prefs[Keys.SFX_VOLUME] = next.sfxVolume
            prefs[Keys.SHOW_JOYSTICK] = next.showJoystick
            prefs[Keys.CAMERA_SPEED] = next.cameraSpeed
        }
    }
}
