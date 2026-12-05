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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.foundation.layout.size
import com.englishcoachai.core.designsystem.rememberSpeaker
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
import com.englishcoachai.core.ai.AiResult
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.speech.SpeechEngine
import com.englishcoachai.core.speech.SpeechEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import com.englishcoachai.core.ai.Correction
import com.englishcoachai.core.ai.SessionEvaluation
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
import kotlinx.coroutines.flow.first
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
    val evaluating: Boolean = false,
    val evaluationError: String? = null,
    val listening: Boolean = false,
    val partial: String = "",
    val voiceError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TutorChatViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: ConversationRepository,
    private val engine: SpeechEngine,
    private val prefs: PreferencesRepository,
    assessments: AssessmentRepository,
) : ViewModel() {
    private val route = savedState.toRoute<TutorChatRoute>()
    val voiceMode: Boolean = route.voice
    val voiceConsent = prefs.preferences.map<_, Boolean?> { it.voiceRecordingConsent }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Vitesse de lecture adaptée au niveau de travail : plus lente aux niveaux A. */
    val speechRate: StateFlow<Float> = assessments.priorities.map { p ->
        when (p?.workingLevel) {
            CefrLevel.A1, CefrLevel.A2, null -> 0.8f
            CefrLevel.B1 -> 0.9f
            else -> 1.0f
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0.9f)

    private var dictation: Job? = null

    /** Dictée en direct : le texte reconnu est envoyé au professeur. Aucun audio n'est conservé. */
    fun toggleDictation() {
        if (_ui.value.listening) { engine.stop(); return }
        _ui.update { it.copy(listening = true, partial = "", voiceError = null) }
        dictation?.cancel()
        dictation = viewModelScope.launch {
            engine.dictate().collect { e ->
                when (e) {
                    is SpeechEvent.Partial -> _ui.update { it.copy(partial = e.text) }
                    is SpeechEvent.Result -> { _ui.update { it.copy(listening = false, partial = "") }; send(e.hypotheses.first()) }
                    is SpeechEvent.Error -> _ui.update { it.copy(listening = false, partial = "", voiceError = e.error.messageFr) }
                    else -> Unit
                }
            }
            _ui.update { it.copy(listening = false) }
        }
    }

    fun acceptVoiceConsent(then: () -> Unit) = viewModelScope.launch { prefs.setVoiceRecordingConsent(true); then() }

    override fun onCleared() { engine.stop() }
    val mode: TutorMode = runCatching { TutorMode.valueOf(route.mode) }.getOrDefault(TutorMode.FREE)
    private val sessionId = MutableStateFlow<Long?>(route.sessionId.takeIf { it > 0 })
    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui

    val messages: StateFlow<List<ConversationMessage>> = sessionId.filterNotNull().flatMapLatest { repo.messages(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val evaluation: StateFlow<SessionEvaluation?> = sessionId.filterNotNull().flatMapLatest { repo.evaluation(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Termine la séance et demande l'évaluation à l'IA (jamais simulée hors ligne). */
    fun evaluate() {
        val id = sessionId.value ?: return
        if (_ui.value.evaluating) return
        _ui.update { it.copy(evaluating = true, evaluationError = null) }
        viewModelScope.launch {
            val r = repo.evaluate(id)
            _ui.update {
                it.copy(evaluating = false, evaluationError = (r as? AiResult.Failure)?.let { f ->
                    when (val e = f.error) {
                        is AiError.Unexpected -> e.message
                        else -> "Évaluation indisponible. " + degradedMessage(e).substringAfter(": ").substringBefore(" :")
                    }
                })
            }
        }
    }

    init {
        if (sessionId.value == null) viewModelScope.launch {
            val id = savedState.get<Long>(KEY_SESSION) ?: repo.startSession(mode, route.scenarioId.takeIf { it > 0 })
            savedState[KEY_SESSION] = id
            sessionId.value = id
        }
    }

    fun send(text: String) {
        if (text.isBlank() || _ui.value.sending) return
        _ui.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            // La séance est créée de façon asynchrone à l'ouverture : on l'attend plutôt que de perdre le message.
            val id = sessionId.filterNotNull().first()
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
    AiError.Unauthorized -> "Code d'accès absent ou refusé : vérifiez-le dans Paramètres. Professeur hors ligne en attendant."
    AiError.Refused -> "Le professeur IA n'a pas pu répondre à ce message : reformulez-le. Réponse hors ligne en attendant."
}

@Composable
fun TutorChatScreen(
    title: String,
    messages: List<ConversationMessage>,
    ui: ChatUiState,
    evaluation: SessionEvaluation?,
    onEvaluate: () -> Unit,
    voice: VoiceControls?,
    onSend: (String) -> Unit,
    onToggleCorrections: () -> Unit,
    onClearCorrections: () -> Unit,
    onBack: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }
    // Affiche l'évaluation (ou son erreur) dès qu'elle arrive : elle est ajoutée en fin de conversation.
    LaunchedEffect(evaluation, ui.evaluationError, ui.evaluating) {
        if (evaluation != null || ui.evaluationError != null || ui.evaluating) {
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) listState.animateScrollToItem(last)
        }
    }
    EcScreen(title, onBack = onBack, actions = {
        TextButton(onClick = onEvaluate, enabled = !ui.evaluating && messages.any { it.role == MessageRole.USER },
            modifier = Modifier.testTag("evaluate_session")) { Text("Évaluer") }
    }) { _ ->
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
                if (ui.evaluating) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                ui.evaluationError?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("evaluation_error")) } }
                evaluation?.let { item { EvaluationCard(it) } }
            }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }
            if (ui.pendingCorrections.isNotEmpty() && !ui.showCorrections) {
                AssistChip(onClick = onToggleCorrections, label = { Text("${ui.pendingCorrections.size} correction(s) à revoir") }, modifier = Modifier.padding(horizontal = 16.dp))
            }
            HorizontalDivider()
            voice?.let { VoiceBar(it, ui, messages) }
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
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.testTag("correction_report")) {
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

@Composable
private fun EvaluationCard(e: SessionEvaluation) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.testTag("evaluation_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Évaluation de la séance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            e.criteria.forEach { c ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.labelFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(c.score?.let { "$it / 5" } ?: "Non évalué", style = MaterialTheme.typography.labelLarge)
                    }
                    c.score?.let { s -> LinearProgressIndicator(progress = { s / 5f }, modifier = Modifier.fillMaxWidth()) }
                    if (c.commentFr.isNotBlank()) Text(c.commentFr, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (e.strengthsFr.isNotEmpty()) Text("Points forts : " + e.strengthsFr.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            if (e.improvementsFr.isNotEmpty()) Text("À travailler : " + e.improvementsFr.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            Text("Évaluation de vos messages écrits par l'IA ; la prononciation n'est pas évaluée ici.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Commandes de la conversation vocale (null = conversation écrite). */
class VoiceControls(
    val speechRate: Float,
    val ready: Boolean,
    val onMic: () -> Unit,
)

@Composable
private fun VoiceBar(v: VoiceControls, ui: ChatUiState, messages: List<ConversationMessage>) {
    val speaker = rememberSpeaker()
    var autoRead by rememberSaveable { mutableStateOf(true) }
    val lastTutor = messages.lastOrNull { it.role == MessageRole.TUTOR }
    // Lit chaque nouvelle réponse du professeur, à une vitesse adaptée au niveau.
    LaunchedEffect(lastTutor?.id, autoRead) { if (autoRead && lastTutor != null) speaker.speak(lastTutor.content, v.speechRate) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledIconButton(onClick = v.onMic, enabled = v.ready && !ui.sending, modifier = Modifier.size(64.dp).testTag("voice_mic")) {
                Icon(if (ui.listening) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = if (ui.listening) "Arrêter" else "Parler", modifier = Modifier.size(32.dp))
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(autoRead, { autoRead = it }); Text("  Lecture audio", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { lastTutor?.let { speaker.speak(it.content, v.speechRate * 0.85f) } }) { Text("Répéter plus lentement") }
            }
        }
        when {
            ui.listening -> Text(ui.partial.ifBlank { "Je vous écoute…" }, style = MaterialTheme.typography.bodySmall)
            ui.voiceError != null -> Text(ui.voiceError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("voice_error"))
        }
    }
}
