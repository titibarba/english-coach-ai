package com.englishcoachai.feature.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishcoachai.core.ai.TutorGateway
import com.englishcoachai.core.common.IoDispatcher
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.data.PrivacyRepository
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.model.ThemeMode
import com.englishcoachai.core.model.UserPreferences
import com.englishcoachai.core.model.UserProfile
import com.englishcoachai.core.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import com.englishcoachai.core.ai.AiError
import com.englishcoachai.core.ai.AiResult
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val users: UserRepository,
    private val privacy: PrivacyRepository,
    private val reminders: ReminderScheduler,
    private val gateway: TutorGateway,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    val preferences = prefs.preferences.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())
    val profile = users.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as UserProfile?)
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val usageSummary: String get() = gateway.usage.let { "${it.requests} requête(s) · ${it.inputTokens + it.outputTokens} jetons pendant cette session" }

    fun saveProfile(name: String, occupation: String, goal: Int, days: Int) = viewModelScope.launch {
        users.updateProfile(name, occupation, goal, days); _messages.send("Profil enregistré")
    }
    fun setTheme(m: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(m) }
    fun setSessionMinutes(m: Int) = viewModelScope.launch { prefs.setSessionMinutes(m) }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) = viewModelScope.launch {
        prefs.setReminder(enabled, hour, minute)
        if (enabled) reminders.scheduleDaily(hour, minute) else reminders.cancel()
        _messages.send(if (enabled) "Rappel programmé à %02d h %02d".format(hour, minute) else "Rappel désactivé")
    }

    fun setVoiceConsent(v: Boolean) = viewModelScope.launch { prefs.setVoiceRecordingConsent(v) }
    fun setCloudConsent(v: Boolean) = viewModelScope.launch { prefs.setCloudAiConsent(v) }
    fun setTrainingConsent(v: Boolean) = viewModelScope.launch { prefs.setModelTrainingConsent(v) }

    fun setBackendUrl(url: String) = viewModelScope.launch {
        _messages.send(if (prefs.setBackendUrl(url)) "Adresse du serveur enregistrée" else "Adresse invalide : une URL https:// est requise")
    }

    val hasAccessCode = MutableStateFlow(prefs.hasAccessCode())

    fun saveAccessCode(code: String) = viewModelScope.launch {
        val c = code.trim()
        if (c.isNotEmpty() && c.length < 16) { _messages.send("Le code d'accès doit contenir au moins 16 caractères"); return@launch }
        withContext(io) { prefs.setAccessCode(c.ifEmpty { null }) }
        hasAccessCode.value = c.isNotEmpty()
        _messages.send(if (c.isEmpty()) "Code d'accès supprimé" else "Code d'accès enregistré (chiffré sur l'appareil)")
    }

    fun testConnection() = viewModelScope.launch {
        _messages.send(when (val r = gateway.checkConnection()) {
            is AiResult.Success -> "Connexion réussie · ${r.value.usedTokensToday} / ${r.value.dailyTokenBudget} jetons utilisés aujourd'hui"
            is AiResult.Failure -> when (r.error) {
                AiError.NotConfigured -> "Indiquez d'abord l'adresse du serveur."
                AiError.Unauthorized -> "Code d'accès absent ou refusé par le serveur."
                AiError.Network -> "Serveur injoignable : vérifiez l'adresse et votre connexion."
                else -> "Échec de la connexion (${r.error})."
            }
        })
    }

    fun deleteConversations() = viewModelScope.launch { privacy.deleteAllConversations(); _messages.send("Conversations supprimées") }
    fun deleteAudio() = viewModelScope.launch { val n = privacy.deleteAllAudio(); _messages.send("$n enregistrement(s) audio supprimé(s)") }

    fun export(resolver: ContentResolver, uri: Uri) = viewModelScope.launch {
        runCatching {
            val json = privacy.exportJson()
            withContext(io) { resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("Fichier inaccessible") }
        }.onSuccess { _messages.send("Données exportées") }.onFailure { _messages.send("Échec de l'exportation : ${it.message}") }
    }
}
