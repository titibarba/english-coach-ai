package com.englishcoachai.feature.tutor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.VoiceConsentDialog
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
@Serializable data class TutorChatRoute(val mode: String, val scenarioId: Long = -1, val sessionId: Long = -1, val voice: Boolean = false)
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
        val rate by vm.speechRate.collectAsStateWithLifecycle()
        val consent by vm.voiceConsent.collectAsStateWithLifecycle()
        val context = LocalContext.current
        var askConsent by rememberSaveable { mutableStateOf(false) }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.toggleDictation() }
        val startAfterConsent = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                permission.launch(Manifest.permission.RECORD_AUDIO)
            else vm.toggleDictation()
        }
        val voice = if (!vm.voiceMode) null else VoiceControls(rate, ready = consent != null) {
            when (consent) {
                null -> Unit
                false -> askConsent = true
                true -> startAfterConsent()
            }
        }
        TutorChatScreen(vm.mode.labelFr, messages, ui, evaluation, vm::evaluate, voice, vm::send, vm::toggleCorrections, vm::clearCorrections, onBack)
        if (askConsent) VoiceConsentDialog(onAccept = { askConsent = false; vm.acceptVoiceConsent { startAfterConsent() } }, onDismiss = { askConsent = false })
    }
    composable<VoiceConversationRoute> {
        VoiceConversationScreen({ mode -> openChat(TutorChatRoute(mode.name, voice = true)) }, onBack)
    }
}

@Composable
fun VoiceConversationScreen(openVoiceChat: (TutorMode) -> Unit, onBack: () -> Unit) {
    EcScreen("Conversation vocale", onBack = onBack) { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Parlez avec votre professeur : touchez le micro, répondez en anglais ; ses réponses sont lues à voix haute, " +
                    "plus lentement aux niveaux débutants. Votre message est transcrit par la reconnaissance vocale d'Android ; aucun audio n'est conservé.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            items(TutorMode.entries.filter { it != TutorMode.LISTENING }, key = { it.name }) { m ->
                NavCard(m.labelFr, m.description, m.icon(), { openVoiceChat(m) })
            }
        }
    }
}
