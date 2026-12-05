package com.englishcoachai.feature.pronunciation

import com.englishcoachai.core.designsystem.ChipRow
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.data.PronunciationRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.VoiceConsentDialog
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.model.PronunciationAttemptSummary
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationAnalyzer
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationBank
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationResult
import com.englishcoachai.core.pedagogy.pronunciation.WordStatus
import com.englishcoachai.core.speech.AudioPlayer
import com.englishcoachai.core.speech.SpeechEngine
import com.englishcoachai.core.speech.SpeechEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File
import javax.inject.Inject

@Serializable data class DrillRoute(val code: String)

enum class RecordPhase { IDLE, LISTENING, PROCESSING, RESULT, ERROR }

data class DrillUi(
    val sentenceIndex: Int = 0,
    val phase: RecordPhase = RecordPhase.IDLE,
    val level: Float = 0f,
    val partial: String = "",
    val result: PronunciationResult? = null,
    val audioPath: String? = null,
    val error: String? = null,
    val playing: Boolean = false,
    /** Vrai si la reconnaissance à partir du fichier a échoué : on propose le mode direct. */
    val offerLive: Boolean = false,
)

@HiltViewModel
class DrillViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val engine: SpeechEngine,
    private val repo: PronunciationRepository,
    private val prefs: PreferencesRepository,
    private val player: AudioPlayer,
) : ViewModel() {
    val drill = PronunciationBank.drill(saved.toRoute<DrillRoute>().code) ?: PronunciationBank.drills.first()
    private val _ui = MutableStateFlow(DrillUi())
    val ui: StateFlow<DrillUi> = _ui
    /** null = pas encore chargé : le micro reste inactif pour ne pas demander le consentement à tort. */
    val consent = prefs.preferences.map<_, Boolean?> { it.voiceRecordingConsent }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val history = repo.recent(50).map { l -> l.filter { it.targetText in drill.sentences }.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<PronunciationAttemptSummary>())
    val supportsReplay = engine.supportsRecording
    private var job: Job? = null

    val target: String get() = drill.sentences[_ui.value.sentenceIndex]

    fun selectSentence(i: Int) { if (_ui.value.phase != RecordPhase.LISTENING) _ui.value = DrillUi(sentenceIndex = i) }

    /** Enregistre le consentement PUIS poursuit : l'audio n'est jamais traité avant que le consentement soit écrit. */
    fun acceptConsent(then: () -> Unit) = viewModelScope.launch { prefs.setVoiceRecordingConsent(true); then() }

    fun record(live: Boolean = false) {
        if (_ui.value.phase == RecordPhase.LISTENING) { engine.stop(); return }
        val file = repo.newAudioFile()
        val target = target
        _ui.update { it.copy(phase = RecordPhase.LISTENING, level = 0f, partial = "", result = null, error = null, audioPath = null) }
        job?.cancel()
        job = viewModelScope.launch {
            (if (live) engine.dictate() else engine.recordAndRecognize(file)).collect { e ->
                when (e) {
                    is SpeechEvent.Level -> _ui.update { it.copy(level = e.value) }
                    is SpeechEvent.Partial -> _ui.update { it.copy(partial = e.text) }
                    SpeechEvent.Processing -> _ui.update { it.copy(phase = RecordPhase.PROCESSING) }
                    is SpeechEvent.Result -> {
                        val result = PronunciationAnalyzer.analyze(target, e.hypotheses, e.stats)
                        repo.save(target, drill.code, result, e.audioFile, e.stats, e.confidence)
                        _ui.update { it.copy(phase = RecordPhase.RESULT, result = result, audioPath = e.audioFile?.takeIf { f -> f.exists() }?.absolutePath) }
                    }
                    is SpeechEvent.Error -> _ui.update {
                        it.copy(phase = RecordPhase.ERROR, error = e.error.messageFr, audioPath = e.audioFile?.takeIf { f -> f.exists() }?.absolutePath,
                            // Audio enregistré mais transcription impossible : le service ne gère pas la reconnaissance sur fichier.
                            offerLive = !live && e.audioFile != null && e.stats?.hasSpeech == true)
                    }
                }
            }
        }
    }

    fun replay() {
        val path = _ui.value.audioPath ?: return
        _ui.update { it.copy(playing = true) }
        player.play(File(path)) { _ui.update { it.copy(playing = false) } }
    }

    override fun onCleared() { engine.stop(); player.stop() }
}

internal fun NavGraphBuilder.drillScreen(onBack: () -> Unit) {
    composable<DrillRoute> {
        val vm: DrillViewModel = hiltViewModel()
        val ui by vm.ui.collectAsStateWithLifecycle()
        val consent by vm.consent.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()
        DrillScreen(vm, ui, consent, history, onBack)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrillScreen(vm: DrillViewModel, ui: DrillUi, consent: Boolean?, history: List<PronunciationAttemptSummary>, onBack: () -> Unit) {
    val speaker = rememberSpeaker()
    val context = LocalContext.current
    var askConsent by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.record() }
    fun startAfterConsent() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.RECORD_AUDIO)
        else vm.record()
    }
    fun start() {
        when {
            consent == null -> Unit
            !consent -> askConsent = true
            else -> startAfterConsent()
        }
    }
    val d = vm.drill
    EcScreen("${d.title}  ${d.ipa}", onBack = onBack) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(d.tip, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                d.words.forEach { w -> AssistChip(onClick = { speaker.speak(w.replace(Regex("[↗↘]"), ""), 0.8f) }, label = { Text(w) }) }
            }
            ChipRow {
                d.sentences.indices.forEach { i -> FilterChip(ui.sentenceIndex == i, { vm.selectSentence(i) }, { Text("Phrase ${i + 1}") }) }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(vm.target, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("drill_target"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { speaker.speak(vm.target, 0.95f) }, label = { Text("Écouter") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.VolumeUp, null) })
                        AssistChip(onClick = { speaker.speak(vm.target, 0.7f) }, label = { Text("Lentement") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.VolumeUp, null) })
                    }
                }
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val listening = ui.phase == RecordPhase.LISTENING
                FilledIconButton(onClick = { start() }, enabled = consent != null && ui.phase != RecordPhase.PROCESSING, modifier = Modifier.size(72.dp).testTag("record_button")) {
                    Icon(if (listening) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = if (listening) "Arrêter" else "Lire la phrase à voix haute", modifier = Modifier.size(36.dp))
                }
                when (ui.phase) {
                    RecordPhase.IDLE -> Text("Touchez le micro, puis lisez la phrase.", style = MaterialTheme.typography.bodySmall)
                    RecordPhase.LISTENING -> {
                        LinearProgressIndicator(progress = { ui.level }, modifier = Modifier.fillMaxWidth())
                        Text(ui.partial.ifBlank { "Je vous écoute… l'écoute s'arrête après un silence." }, style = MaterialTheme.typography.bodySmall)
                    }
                    RecordPhase.PROCESSING -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp)); Text("  Analyse…") }
                    RecordPhase.ERROR -> {
                        Text(ui.error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("drill_error"))
                        if (ui.offerLive) {
                            Text("Votre enregistrement est conservé pour la réécoute. La reconnaissance directe fonctionne sur plus d'appareils, " +
                                "mais ne mesure pas le débit ni les pauses.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { vm.record(live = true) }, modifier = Modifier.testTag("retry_live")) { Text("Réessayer en mode direct") }
                        }
                    }
                    RecordPhase.RESULT -> Unit
                }
            }
            ui.result?.let { ResultCard(it) }
            if (ui.audioPath != null) OutlinedButton(onClick = vm::replay, enabled = !ui.playing, modifier = Modifier.fillMaxWidth().testTag("replay")) {
                Icon(Icons.Outlined.PlayArrow, null); Text(if (ui.playing) "  Lecture…" else "  Réécouter ma voix")
            }
            if (!vm.supportsReplay) Text("La réécoute de votre voix nécessite Android 13 ou plus récent.", style = MaterialTheme.typography.labelSmall)
            if (history.isNotEmpty()) {
                Text("Vos dernières tentatives", style = MaterialTheme.typography.titleSmall)
                history.forEach { h -> Text("${(h.matchRatio * 100).toInt()} % · « ${h.transcript} »", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
    // Accepter lance directement l'enregistrement : pas de second toucher, ni de nouvelle demande pendant l'écriture du consentement.
    if (askConsent) VoiceConsentDialog(onAccept = { askConsent = false; vm.acceptConsent { startAfterConsent() } }, onDismiss = { askConsent = false })
}

@Composable
private fun ResultCard(r: PronunciationResult) {
    val ok = Color(0xFF2E7D32); val warn = Color(0xFFB26A00); val bad = MaterialTheme.colorScheme.error
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.testTag("drill_result")) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(buildAnnotatedString {
                r.words.forEachIndexed { i, w ->
                    if (i > 0) append(" ")
                    when (w.status) {
                        WordStatus.MATCHED -> withStyle(SpanStyle(color = ok)) { append(w.target) }
                        WordStatus.SUBSTITUTED -> withStyle(SpanStyle(color = warn, fontWeight = FontWeight.Bold)) { append(w.target) }
                        WordStatus.MISSED -> withStyle(SpanStyle(color = bad, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) { append(w.target) }
                    }
                }
            }, style = MaterialTheme.typography.titleMedium)
            Text("Entendu : « ${r.transcript} »", style = MaterialTheme.typography.bodySmall)
            r.words.filter { it.status == WordStatus.SUBSTITUTED }.forEach { Text("« ${it.target} » compris comme « ${it.heard} »", style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column { Text("${(r.matchRatio * 100).toInt()} %", fontWeight = FontWeight.SemiBold); Text("Intelligibilité", style = MaterialTheme.typography.labelSmall) }
                Column { Text(r.wordsPerMinute?.let { "${it.toInt()}" } ?: "—", fontWeight = FontWeight.SemiBold); Text("Mots/min", style = MaterialTheme.typography.labelSmall) }
                Column { Text(r.pauseCount?.toString() ?: "—", fontWeight = FontWeight.SemiBold); Text("Pauses", style = MaterialTheme.typography.labelSmall) }
            }
            r.tips.forEach { Text("💡 $it", style = MaterialTheme.typography.bodySmall) }
            Text("Vert : reconnu · orange : compris autrement · rouge : non reconnu. La reconnaissance vocale indique ce qu'elle a compris, " +
                "pas la qualité de votre accent.", style = MaterialTheme.typography.labelSmall)
        }
    }
}
