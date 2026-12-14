package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.model.ControlScheme
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "racing_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val CONTROL_SCHEME = stringPreferencesKey("control_scheme")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val COLYSEUS_URL = stringPreferencesKey("colyseus_url")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            controlScheme = ControlScheme.fromName(prefs[Keys.CONTROL_SCHEME]),
            graphicsQuality = GraphicsQuality.fromName(prefs[Keys.GRAPHICS_QUALITY]),
            colyseusServerUrl = prefs[Keys.COLYSEUS_URL] ?: BuildConfig.COLYSEUS_SERVER_URL,
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setControlScheme(scheme: ControlScheme) {
        context.settingsDataStore.edit { it[Keys.CONTROL_SCHEME] = scheme.name }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.settingsDataStore.edit { it[Keys.GRAPHICS_QUALITY] = quality.name }
    }

    suspend fun setColyseusServerUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.COLYSEUS_URL] = url.trim() }
    }
}
