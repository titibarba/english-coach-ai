package com.englishcoachai.feature.tutor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.englishcoachai.core.ai.AiError
import com.englishcoachai.core.ai.Correction
import com.englishcoachai.core.data.ConversationRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.model.ConversationMessage
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.TutorMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatUiState(
    val sending: Boolean = false,
    val degraded: AiError? = null,
    /** Corrections accumulées, présentées en bilan structuré plutôt qu'à chaque message. */
    val pendingCorrections: List<Correction> = emptyList(),
    val showCorrections: Boolean = false,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TutorChatViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: ConversationRepository,
) : ViewModel() {
    private val route = savedState.toRoute<TutorChatRoute>()
    val mode: TutorMode = runCatching { TutorMode.valueOf(route.mode) }.getOrDefault(TutorMode.FREE)
    private val sessionId = MutableStateFlow<Long?>(route.sessionId.takeIf { it > 0 })
    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui

    val messages: StateFlow<List<ConversationMessage>> = sessionId.filterNotNull().flatMapLatest { repo.messages(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (sessionId.value == null) viewModelScope.launch {
            val id = savedState.get<Long>(KEY_SESSION) ?: repo.startSession(mode, route.scenarioId.takeIf { it > 0 })
            savedState[KEY_SESSION] = id
            sessionId.value = id
        }
    }

    fun send(text: String) {
        val id = sessionId.value ?: return
        if (text.isBlank() || _ui.value.sending) return
        _ui.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            runCatching { repo.send(id, text) }
                .onSuccess { r ->
                    _ui.update {
                        val all = it.pendingCorrections + r.corrections
                        it.copy(sending = false, degraded = r.gateway.degradedReason, pendingCorrections = all,
                            showCorrections = it.showCorrections || all.size >= CORRECTION_BATCH)
                    }
                }
                .onFailure { e -> _ui.update { it.copy(sending = false, error = e.message ?: "Erreur inattendue") } }
        }
    }

    fun toggleCorrections() = _ui.update { it.copy(showCorrections = !it.showCorrections) }
    fun clearCorrections() = _ui.update { it.copy(pendingCorrections = emptyList(), showCorrections = false) }

    private companion object {
        const val KEY_SESSION = "session_id"
        /** Bilan proposé automatiquement à partir de 3 corrections. */
        const val CORRECTION_BATCH = 3
    }
}

internal fun degradedMessage(e: AiError): String = when (e) {
    AiError.NotConfigured -> "Mode hors ligne : professeur scripté. Configurez le serveur IA dans Paramètres pour des réponses personnalisées."
    AiError.ConsentRequired -> "Mode hors ligne : activez le consentement « Professeur IA en ligne » dans Paramètres."
    AiError.Network -> "Service IA injoignable : bascule temporaire sur le professeur hors ligne."
    AiError.RateLimited -> "Trop de messages rapprochés : réponse hors ligne. Réessayez dans un instant."
    AiError.QuotaExceeded -> "Quota d'utilisation IA atteint : professeur hors ligne jusqu'au renouvellement."
    is AiError.Server -> "Le service IA est indisponible (code ${e.code}) : professeur hors ligne."
    is AiError.Unexpected -> "Réponse IA inutilisable : professeur hors ligne."
}

@Composable
fun TutorChatScreen(
    title: String,
    messages: List<ConversationMessage>,
    ui: ChatUiState,
    onSend: (String) -> Unit,
    onToggleCorrections: () -> Unit,
    onClearCorrections: () -> Unit,
    onBack: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }
    EcScreen(title, onBack = onBack) { _ ->
        Column(Modifier.fillMaxSize().imePadding()) {
            ui.degraded?.let {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CloudOff, null, Modifier.padding(end = 8.dp))
                        Text(degradedMessage(it), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (ui.sending) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().testTag("chat_list"), state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { Bubble(it) }
                if (ui.showCorrections && ui.pendingCorrections.isNotEmpty()) item { CorrectionReport(ui.pendingCorrections, onClearCorrections) }
            }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }
            if (ui.pendingCorrections.isNotEmpty() && !ui.showCorrections) {
                AssistChip(onClick = onToggleCorrections, label = { Text("${ui.pendingCorrections.size} correction(s) à revoir") }, modifier = Modifier.padding(horizontal = 16.dp))
            }
            HorizontalDivider()
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f).testTag("chat_input"),
                    placeholder = { Text("Write your answer in English…") }, maxLines = 4,
                )
                IconButton(onClick = { onSend(input); input = "" }, enabled = input.isNotBlank() && !ui.sending) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer")
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ConversationMessage) {
    val mine = m.role == MessageRole.USER
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(m.content, Modifier.padding(12.dp), color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun CorrectionReport(items: List<Correction>, onDone: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bilan des corrections", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            items.forEach { c ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(c.category.labelFr, style = MaterialTheme.typography.labelMedium)
                    Text("Votre phrase : ${c.original}", style = MaterialTheme.typography.bodySmall)
                    Text("Correction : ${c.corrected}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(c.explanationFr, style = MaterialTheme.typography.bodySmall)
                    c.naturalAlternative?.let { Text("Plus naturel : $it", style = MaterialTheme.typography.bodySmall) }
                    c.practiceSentence?.let { Text("À pratiquer : $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
            TextButton(onClick = onDone) { Text("J'ai compris") }
        }
    }
}
