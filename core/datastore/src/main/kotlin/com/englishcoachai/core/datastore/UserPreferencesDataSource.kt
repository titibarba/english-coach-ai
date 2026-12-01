package com.englishcoachai.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.englishcoachai.core.model.ThemeMode
import com.englishcoachai.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesDataSource @Inject constructor(private val store: DataStore<Preferences>) {

    val preferences: Flow<UserPreferences> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            val d = UserPreferences()
            UserPreferences(
                themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
                sessionMinutes = p[SESSION_MINUTES] ?: d.sessionMinutes,
                reminderEnabled = p[REMINDER_ENABLED] ?: d.reminderEnabled,
                reminderHour = p[REMINDER_HOUR] ?: d.reminderHour,
                reminderMinute = p[REMINDER_MINUTE] ?: d.reminderMinute,
                voiceRecordingConsent = p[VOICE_CONSENT] ?: d.voiceRecordingConsent,
                cloudAiConsent = p[CLOUD_AI_CONSENT] ?: d.cloudAiConsent,
                modelTrainingConsent = p[TRAINING_CONSENT] ?: d.modelTrainingConsent,
                backendUrl = p[BACKEND_URL] ?: d.backendUrl,
                contentSeedVersion = p[SEED_VERSION] ?: d.contentSeedVersion,
                onboardingCompleted = p[ONBOARDING_DONE] ?: d.onboardingCompleted,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[THEME] = mode.name }
    suspend fun setSessionMinutes(minutes: Int) = store.edit { it[SESSION_MINUTES] = minutes.coerceIn(5, 120) }
    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) = store.edit {
        it[REMINDER_ENABLED] = enabled; it[REMINDER_HOUR] = hour.coerceIn(0, 23); it[REMINDER_MINUTE] = minute.coerceIn(0, 59)
    }
    suspend fun setVoiceRecordingConsent(value: Boolean) = store.edit { it[VOICE_CONSENT] = value }
    suspend fun setCloudAiConsent(value: Boolean) = store.edit { it[CLOUD_AI_CONSENT] = value }
    suspend fun setModelTrainingConsent(value: Boolean) = store.edit { it[TRAINING_CONSENT] = value }
    suspend fun setBackendUrl(url: String) = store.edit { it[BACKEND_URL] = url.trim() }
    suspend fun setContentSeedVersion(version: Int) = store.edit { it[SEED_VERSION] = version }
    suspend fun setOnboardingCompleted(value: Boolean) = store.edit { it[ONBOARDING_DONE] = value }

    private companion object {
        val THEME = stringPreferencesKey("theme_mode")
        val SESSION_MINUTES = intPreferencesKey("session_minutes")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val VOICE_CONSENT = booleanPreferencesKey("consent_voice_recording")
        val CLOUD_AI_CONSENT = booleanPreferencesKey("consent_cloud_ai")
        val TRAINING_CONSENT = booleanPreferencesKey("consent_model_training")
        val BACKEND_URL = stringPreferencesKey("backend_url")
        val SEED_VERSION = intPreferencesKey("content_seed_version")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
    }
}
