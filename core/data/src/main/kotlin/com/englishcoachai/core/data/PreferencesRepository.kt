package com.englishcoachai.core.data

import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.model.ThemeMode
import com.englishcoachai.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepository @Inject constructor(
    private val ds: UserPreferencesDataSource,
    private val accessCodes: com.englishcoachai.core.ai.AccessCodeStore,
) {
    /** Code d'accès au serveur IA (chiffré sur l'appareil). Jamais exporté ni journalisé. */
    fun hasAccessCode(): Boolean = !accessCodes.get().isNullOrBlank()
    fun setAccessCode(code: String?) = accessCodes.set(code)

    val preferences: Flow<UserPreferences> = ds.preferences
    suspend fun setThemeMode(mode: ThemeMode) { ds.setThemeMode(mode) }
    suspend fun setSessionMinutes(minutes: Int) { ds.setSessionMinutes(minutes) }
    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) { ds.setReminder(enabled, hour, minute) }
    suspend fun setVoiceRecordingConsent(v: Boolean) { ds.setVoiceRecordingConsent(v) }
    suspend fun setCloudAiConsent(v: Boolean) { ds.setCloudAiConsent(v) }
    suspend fun setModelTrainingConsent(v: Boolean) { ds.setModelTrainingConsent(v) }

    /** N'accepte que des URL HTTPS : les échanges avec le backend doivent être chiffrés en transit. */
    suspend fun setBackendUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty() && !isValidBackendUrl(trimmed)) return false
        ds.setBackendUrl(trimmed)
        return true
    }

    companion object {
        fun isValidBackendUrl(url: String): Boolean =
            Regex("^https://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/[^\\s]*)?$").matches(url)
    }
}
