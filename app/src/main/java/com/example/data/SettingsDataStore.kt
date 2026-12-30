package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "car_racing_nepal_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val TIME_MODE = stringPreferencesKey("time_mode")
        val ENGINE_SOUND = booleanPreferencesKey("engine_sound")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val CONTROL_MODE = stringPreferencesKey("control_mode")
        val HIGH_QUALITY = booleanPreferencesKey("high_quality")
        val CAMERA_MODE = stringPreferencesKey("camera_mode")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            timeMode = prefs[Keys.TIME_MODE]?.let { runCatching { TimeOfDayMode.valueOf(it) }.getOrNull() }
                ?: TimeOfDayMode.AUTO,
            engineSoundEnabled = prefs[Keys.ENGINE_SOUND] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            controlMode = prefs[Keys.CONTROL_MODE]?.let { runCatching { ControlMode.valueOf(it) }.getOrNull() }
                ?: ControlMode.WHEEL,
            highQuality = prefs[Keys.HIGH_QUALITY] ?: true,
            defaultCameraMode = prefs[Keys.CAMERA_MODE]?.let { runCatching { CameraViewMode.valueOf(it) }.getOrNull() }
                ?: CameraViewMode.CHASE,
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                timeMode = prefs[Keys.TIME_MODE]?.let { runCatching { TimeOfDayMode.valueOf(it) }.getOrNull() }
                    ?: TimeOfDayMode.AUTO,
                engineSoundEnabled = prefs[Keys.ENGINE_SOUND] ?: true,
                musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
                sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
                masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
                controlMode = prefs[Keys.CONTROL_MODE]?.let { runCatching { ControlMode.valueOf(it) }.getOrNull() }
                    ?: ControlMode.WHEEL,
                highQuality = prefs[Keys.HIGH_QUALITY] ?: true,
                defaultCameraMode = prefs[Keys.CAMERA_MODE]?.let { runCatching { CameraViewMode.valueOf(it) }.getOrNull() }
                    ?: CameraViewMode.CHASE,
            )
            val next = transform(current)
            prefs[Keys.TIME_MODE] = next.timeMode.name
            prefs[Keys.ENGINE_SOUND] = next.engineSoundEnabled
            prefs[Keys.MUSIC_ENABLED] = next.musicEnabled
            prefs[Keys.SFX_ENABLED] = next.sfxEnabled
            prefs[Keys.MASTER_VOLUME] = next.masterVolume.coerceIn(0f, 1f)
            prefs[Keys.CONTROL_MODE] = next.controlMode.name
            prefs[Keys.HIGH_QUALITY] = next.highQuality
            prefs[Keys.CAMERA_MODE] = next.defaultCameraMode.name
        }
    }
}
