package com.englishcoachai.feature.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.data.ListeningRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.model.ListeningExercise
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object ListeningRoute
@Serializable data class ListeningExerciseRoute(val code: String)

@HiltViewModel
class ListeningViewModel @Inject constructor(repo: ListeningRepository) : ViewModel() {
    val exercises = repo.exercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recommendation = repo.recommendation.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

fun NavGraphBuilder.listeningScreens(onBack: () -> Unit, openExercise: (String) -> Unit, openListeningTutor: () -> Unit) {
    composable<ListeningRoute> {
        val vm: ListeningViewModel = hiltViewModel()
        val exercises by vm.exercises.collectAsStateWithLifecycle()
        val rec by vm.recommendation.collectAsStateWithLifecycle()
        EcScreen("Compréhension orale", onBack = onBack) { pad ->
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rec?.let { r ->
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Recommandé pour vous", style = MaterialTheme.typography.labelLarge)
                                Text(r.exercise.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(r.reasonFr, style = MaterialTheme.typography.bodySmall)
                                Button(onClick = { openExercise(r.exercise.code) }, modifier = Modifier.testTag("listening_recommended")) { Text("Commencer") }
                            }
                        }
                    }
                }
                item { NavCard("Écoute active avec le professeur", "Le professeur dit une phrase et vous pose une question", Icons.Outlined.Headphones, openListeningTutor) }
                exercises.groupBy { it.level }.toSortedMap().forEach { (level, list) ->
                    item { SectionTitle("Niveau ${level.code}") }
                    items(list, key = { it.code }) { e ->
                        NavCard(e.title, "${e.speed.labelFr} · accent ${e.accent.labelFr.lowercase()} · ${e.questions.size} questions",
                            Icons.Outlined.Headphones, { openExercise(e.code) },
                            trailing = e.bestScore?.let { "${(it * 100).toInt()} %" })
                    }
                }
            }
        }
    }
    composable<ListeningExerciseRoute> {
        val vm: ListeningExerciseViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        ListeningExerciseScreen(s, vm, onBack) { code -> openExercise(code) }
    }
}

data class ExerciseState(
    val exercise: ListeningExercise? = null,
    val plays: Int = 0,
    val answers: Map<Int, Int> = emptyMap(),
    val submitted: Boolean = false,
    val accentFallback: Boolean = false,
)

@HiltViewModel
class ListeningExerciseViewModel @Inject constructor(
    saved: SavedStateHandle, private val repo: ListeningRepository, private val clock: AppClock,
) : ViewModel() {
    private val code = saved.toRoute<ListeningExerciseRoute>().code
    private val _state = MutableStateFlow(ExerciseState())
    val state: StateFlow<ExerciseState> = _state
    val next = repo.recommendation.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val startedAt = clock.nowMillis()

    init { viewModelScope.launch { _state.update { it.copy(exercise = repo.exercise(code)) } } }

    fun played(accentAvailable: Boolean) = _state.update { it.copy(plays = it.plays + 1, accentFallback = !accentAvailable) }
    fun select(q: Int, option: Int) = _state.update { if (it.submitted) it else it.copy(answers = it.answers + (q to option)) }

    fun submit() {
        val s = _state.value
        val ex = s.exercise ?: return
        if (s.submitted || s.answers.size < ex.questions.size) return
        _state.update { it.copy(submitted = true) }
        val correct = ex.questions.indices.count { s.answers[it] == ex.questions[it].answerIndex }
        viewModelScope.launch { repo.record(ex, correct, ((clock.nowMillis() - startedAt) / 1000).toInt()) }
    }
}

@Composable
private fun ListeningExerciseScreen(s: ExerciseState, vm: ListeningExerciseViewModel, onBack: () -> Unit, openNext: (String) -> Unit) {
    val ex = s.exercise
    val speaker = rememberSpeaker()
    val next by vm.next.collectAsStateWithLifecycle()
    EcScreen(ex?.title ?: "Écoute", onBack = { speaker.stop(); onBack() }) { pad ->
        if (ex == null) return@EcScreen
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LevelBadge(ex.level)
                Text("  Vitesse ${ex.speed.labelFr.lowercase()} · accent ${ex.accent.labelFr.lowercase()}", style = MaterialTheme.typography.bodySmall)
            }
            Text("Écoutez le dialogue, autant de fois que nécessaire, puis répondez. La transcription s'affiche après la correction.",
                style = MaterialTheme.typography.bodyMedium)
            Button(onClick = {
                val ok = speaker.speakDialogue(ex.lines.map { it.speaker to it.text }, ex.accent.tag, ex.speed.rate)
                vm.played(ok)
            }, enabled = speaker.isAvailable, modifier = Modifier.fillMaxWidth().testTag("listening_play")) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, null)
                Text(if (s.plays == 0) "  Écouter le dialogue" else "  Réécouter (${s.plays} écoute${if (s.plays > 1) "s" else ""})")
            }
            if (!speaker.isAvailable) Text("Synthèse vocale anglaise indisponible sur cet appareil : installez une voix anglaise dans les paramètres d'Android.",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (s.accentFallback) Text("L'accent ${ex.accent.labelFr.lowercase()} n'est pas installé sur cet appareil : voix canadienne utilisée.",
                style = MaterialTheme.typography.labelSmall)
            if (s.plays > 0 || s.submitted || !speaker.isAvailable) {
                ex.questions.forEachIndexed { qi, q ->
                    Text("${qi + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    q.options.forEachIndexed { oi, o ->
                        val color = when {
                            !s.submitted -> Color.Unspecified
                            oi == q.answerIndex -> Color(0xFF2E7D32)
                            s.answers[qi] == oi -> MaterialTheme.colorScheme.error
                            else -> Color.Unspecified
                        }
                        Row(Modifier.fillMaxWidth().selectable(s.answers[qi] == oi, role = Role.RadioButton) { vm.select(qi, oi) }.testTag("q${qi}_o$oi"),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(s.answers[qi] == oi, null)
                            Text(o, color = color, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (!s.submitted) Button(onClick = vm::submit, enabled = s.answers.size == ex.questions.size,
                    modifier = Modifier.fillMaxWidth().testTag("listening_submit")) { Text("Valider mes réponses") }
            }
            if (s.submitted) {
                val correct = ex.questions.indices.count { s.answers[it] == ex.questions[it].answerIndex }
                Text("Résultat : $correct / ${ex.questions.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("listening_score"))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Transcription", style = MaterialTheme.typography.labelLarge)
                        ex.lines.forEach { Text("${it.speaker} : ${it.text}", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                next?.exercise?.takeIf { it.code != ex.code }?.let { n ->
                    OutlinedButton(onClick = { speaker.stop(); openNext(n.code) }, modifier = Modifier.fillMaxWidth()) { Text("Exercice suivant : ${n.title}") }
                }
            }
        }
    }
}
