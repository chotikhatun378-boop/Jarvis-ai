package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_preferences")

data class JarvisPreferences(
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 0.90f,
    val languageTag: String = "en-IN",
    val preferredVoiceName: String = "",
    val autoSpeak: Boolean = true,
    val historyConsent: Boolean = true,
    val memoryConsent: Boolean = false,
    val wakeServiceEnabled: Boolean = false
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val PREFERRED_VOICE = stringPreferencesKey("preferred_voice_name")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val HISTORY_CONSENT = booleanPreferencesKey("history_consent")
        val MEMORY_CONSENT = booleanPreferencesKey("memory_consent")
        val WAKE_SERVICE_ENABLED = booleanPreferencesKey("wake_service_enabled")
    }

    val preferencesFlow: Flow<JarvisPreferences> = context.jarvisDataStore.data.map { prefs ->
        JarvisPreferences(
            voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 0.90f,
            languageTag = prefs[Keys.LANGUAGE_TAG] ?: "en-IN",
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE] ?: "",
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            historyConsent = prefs[Keys.HISTORY_CONSENT] ?: true,
            memoryConsent = prefs[Keys.MEMORY_CONSENT] ?: false,
            wakeServiceEnabled = prefs[Keys.WAKE_SERVICE_ENABLED] ?: false
        )
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.jarvisDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.6f, 1.4f) }
    }

    suspend fun setLanguageTag(tag: String) {
        context.jarvisDataStore.edit { it[Keys.LANGUAGE_TAG] = tag }
    }

    suspend fun setPreferredVoice(name: String) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_VOICE] = name }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setHistoryConsent(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.HISTORY_CONSENT] = enabled }
    }

    suspend fun setMemoryConsent(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.MEMORY_CONSENT] = enabled }
    }

    suspend fun setWakeServiceEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_SERVICE_ENABLED] = enabled }
    }
}
