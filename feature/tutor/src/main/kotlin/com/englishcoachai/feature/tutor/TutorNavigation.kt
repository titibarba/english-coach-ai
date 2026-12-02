package com.englishcoachai.feature.tutor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.model.TutorMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object TutorRoute
@Serializable data class TutorChatRoute(val mode: String, val scenarioId: Long = -1, val sessionId: Long = -1)
@Serializable data object VoiceConversationRoute

fun NavGraphBuilder.tutorScreens(
    openChat: (TutorChatRoute) -> Unit,
    openVoice: () -> Unit,
    openSettings: () -> Unit,
    onBack: () -> Unit,
) {
    composable<TutorRoute> { TutorHomeScreen(onMode = { openChat(TutorChatRoute(it.name)) }, onVoice = openVoice) }
    composable<TutorChatRoute> {
        val vm: TutorChatViewModel = hiltViewModel()
        val messages by vm.messages.collectAsStateWithLifecycle()
        val ui by vm.ui.collectAsStateWithLifecycle()
        val evaluation by vm.evaluation.collectAsStateWithLifecycle()
        TutorChatScreen(vm.mode.labelFr, messages, ui, evaluation, vm::evaluate, vm::send, vm::toggleCorrections, vm::clearCorrections, onBack)
    }
    composable<VoiceConversationRoute> {
        val vm: VoiceViewModel = hiltViewModel()
        val consent by vm.consent.collectAsStateWithLifecycle()
        VoiceConversationScreen(consent, openSettings, { openChat(TutorChatRoute(TutorMode.FREE.name)) }, onBack)
    }
}

@HiltViewModel
class VoiceViewModel @Inject constructor(prefs: PreferencesRepository) : ViewModel() {
    val consent = prefs.preferences.map { it.voiceRecordingConsent }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}

@Composable
fun VoiceConversationScreen(consent: Boolean, openSettings: () -> Unit, openText: () -> Unit, onBack: () -> Unit) {
    EcScreen("Conversation vocale", onBack = onBack) { pad ->
        Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Parlez avec votre professeur : reconnaissance vocale en anglais nord-américain, réponse lue à voix haute, vitesse adaptée à votre niveau.",
                style = MaterialTheme.typography.bodyMedium)
            PhaseNotice(6, "Enregistrement, transcription et synthèse vocale de la conversation. En attendant, utilisez la conversation écrite.")
            Text(
                if (consent) "Consentement à l'enregistrement vocal : accordé." else "Consentement à l'enregistrement vocal : non accordé. Il sera demandé avant tout enregistrement.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = openText) { Text("Conversation écrite") }
            if (!consent) Button(onClick = openSettings) { Text("Gérer mes consentements") }
        }
    }
}
