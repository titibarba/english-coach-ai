package com.englishcoachai.feature.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.englishcoachai.core.data.GrammarRepository
import com.englishcoachai.core.data.LessonRepository
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.data.ProgressRepository
import com.englishcoachai.core.data.VocabularyRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.ExerciseFeedback
import com.englishcoachai.core.designsystem.GrammarExerciseCard
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.model.LessonDetail
import com.englishcoachai.core.model.LessonStep
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.UserMistake
import com.englishcoachai.core.model.VocabularyItem
import com.englishcoachai.core.pedagogy.ExerciseSelector
import com.englishcoachai.core.pedagogy.GrammarChecker
import com.englishcoachai.core.pedagogy.LessonTiming
import com.englishcoachai.core.pedagogy.RecallQuality
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data class LessonRunRoute(val lessonId: Long)

data class RunStep(val fullIndex: Int, val step: LessonStep, val minutes: Int)

data class RunUi(
    val loading: Boolean = true,
    val detail: LessonDetail? = null,
    val steps: List<RunStep> = emptyList(),
    val pos: Int = 0,
    val stepStartedAt: Long = 0,
    val cards: List<VocabularyItem> = emptyList(),
    val cardIndex: Int = 0,
    val revealed: Boolean = false,
    val cardsReviewed: Int = 0,
    val exercises: List<GrammarExercise> = emptyList(),
    val exIndex: Int = 0,
    val feedback: ExerciseFeedback? = null,
    val grammarCorrect: Int = 0,
    val grammarAnswered: Int = 0,
    val chatOpened: Boolean = false,
    val mistakes: List<UserMistake> = emptyList(),
    val finished: Boolean = false,
) {
    val current: RunStep? get() = steps.getOrNull(pos)
}

@HiltViewModel
class LessonRunViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val lessons: LessonRepository,
    private val vocabulary: VocabularyRepository,
    private val grammar: GrammarRepository,
    private val progress: ProgressRepository,
    private val prefs: PreferencesRepository,
    private val clock: AppClock,
) : ViewModel() {
    val lessonId = saved.toRoute<LessonRunRoute>().lessonId
    private val _ui = MutableStateFlow(RunUi())
    val ui: StateFlow<RunUi> = _ui
    private var loggedAtStepStart = 0
    private var exerciseShownAt = 0L

    init {
        viewModelScope.launch {
            val summary = lessons.start(lessonId)
            val detail = lessons.detail(lessonId) ?: return@launch
            val minutes = prefs.preferences.first().sessionMinutes
            val timed = LessonTiming.steps(detail.steps, minutes)
            val steps = timed.map { (s, m) -> RunStep(detail.steps.indexOf(s), s, m) }
            // Reprise : première étape non terminée de la leçon.
            val pos = steps.indexOfFirst { it.fullIndex >= (summary?.currentStep ?: 0) }.let { if (it < 0) steps.lastIndex else it }
            _ui.value = RunUi(loading = false, detail = detail, steps = steps, pos = pos)
            enterStep()
        }
    }

    private suspend fun enterStep() {
        val step = _ui.value.current ?: return
        loggedAtStepStart = lessons.todaySeconds()
        _ui.update { it.copy(stepStartedAt = clock.nowMillis(), chatOpened = false, revealed = false, feedback = null) }
        when (step.step.type) {
            SegmentType.VOCABULARY -> {
                val cards = vocabulary.reviewQueue(step.minutes * 3, step.step.vocabularyCategory)
                    .ifEmpty { vocabulary.reviewQueue(step.minutes * 3, null) }
                _ui.update { it.copy(cards = cards, cardIndex = 0) }
            }
            SegmentType.GRAMMAR -> {
                val set = grammar.practiceSet(step.step.grammarTopic ?: "Present simple", ExerciseSelector.countFor(step.minutes), seed = lessonId)
                _ui.update { it.copy(exercises = set, exIndex = 0) }
                exerciseShownAt = clock.nowMillis()
            }
            SegmentType.REVIEW -> _ui.update { it.copy(mistakes = progress.recurringMistakes(3).first()) }
            else -> Unit
        }
    }

    fun reveal() = _ui.update { it.copy(revealed = true) }

    fun grade(q: RecallQuality) {
        val card = _ui.value.cards.getOrNull(_ui.value.cardIndex) ?: return
        _ui.update { it.copy(cardIndex = it.cardIndex + 1, revealed = false, cardsReviewed = it.cardsReviewed + 1) }
        viewModelScope.launch { vocabulary.review(card.id, q) }
    }

    fun submit(answer: String) {
        val ex = _ui.value.exercises.getOrNull(_ui.value.exIndex) ?: return
        val ok = GrammarChecker.isCorrect(ex, answer)
        _ui.update { it.copy(feedback = ExerciseFeedback(ok, answer), grammarAnswered = it.grammarAnswered + 1, grammarCorrect = it.grammarCorrect + if (ok) 1 else 0) }
        val seconds = ((clock.nowMillis() - exerciseShownAt) / 1000).toInt()
        viewModelScope.launch { grammar.recordAnswer(ex, answer, seconds) }
    }

    fun nextExercise() { _ui.update { it.copy(exIndex = it.exIndex + 1, feedback = null) }; exerciseShownAt = clock.nowMillis() }

    fun markChatOpened() = _ui.update { it.copy(chatOpened = true) }

    suspend fun scenarioId(code: String?): Long = code?.let { lessons.scenarioId(it) } ?: -1

    /** Termine l'étape courante (temps enregistré sans double comptage) et passe à la suivante. */
    fun nextStep() {
        val s = _ui.value
        val step = s.current ?: return
        viewModelScope.launch {
            val wall = ((clock.nowMillis() - s.stepStartedAt) / 1000).toInt()
            val logged = lessons.todaySeconds() - loggedAtStepStart
            val nextFull = s.steps.getOrNull(s.pos + 1)?.fullIndex ?: (step.fullIndex + 1)
            lessons.completeStep(lessonId, nextFull, wall, logged)
            if (s.pos + 1 < s.steps.size) { _ui.update { it.copy(pos = it.pos + 1) }; enterStep() }
            else {
                val score = if (s.grammarAnswered > 0) s.grammarCorrect / s.grammarAnswered.toFloat() else null
                lessons.complete(lessonId, score)
                _ui.update { it.copy(finished = true) }
            }
        }
    }
}

internal fun NavGraphBuilder.lessonRunScreen(onBack: () -> Unit, openChat: (String, Long) -> Unit, openAssessment: () -> Unit) {
    composable<LessonRunRoute> {
        val vm: LessonRunViewModel = hiltViewModel()
        val ui by vm.ui.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        LessonRunScreen(ui, vm, onBack, openAssessment) { step ->
            vm.markChatOpened()
            scope.launch { openChat((step.tutorMode ?: TutorMode.FREE).name, vm.scenarioId(step.scenarioCode)) }
        }
    }
}

@Composable
private fun LessonRunScreen(ui: RunUi, vm: LessonRunViewModel, onBack: () -> Unit, openAssessment: () -> Unit, onOpenChat: (LessonStep) -> Unit) {
    EcScreen(ui.detail?.summary?.title ?: "Cours", onBack = onBack) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ui.loading) return@Column
            if (ui.finished) { Finished(ui, onBack); return@Column }
            val step = ui.current ?: return@Column
            LinearProgressIndicator(progress = { ui.pos / ui.steps.size.toFloat() }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(segmentIcon(step.step.type), null, tint = MaterialTheme.colorScheme.primary)
                Text("  Étape ${ui.pos + 1} / ${ui.steps.size} · ${step.step.type.labelFr}", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("step_title"))
            }
            StepTimer(ui.stepStartedAt, step.minutes)
            when (step.step.type) {
                SegmentType.VOCABULARY -> VocabularyStep(ui, vm)
                SegmentType.GRAMMAR -> GrammarStep(ui, vm)
                SegmentType.CONVERSATION, SegmentType.PROFESSIONAL -> ConversationStep(step.step, ui.chatOpened) { onOpenChat(step.step) }
                SegmentType.REVIEW -> ReviewStep(ui, step.step, openAssessment)
            }
            val last = ui.pos == ui.steps.lastIndex
            Button(onClick = vm::nextStep, modifier = Modifier.fillMaxWidth().testTag("next_step")) {
                Text(if (last) "Terminer le cours" else "Étape suivante")
            }
        }
    }
}

/** Minuterie indicative : elle guide sans jamais bloquer ni pénaliser. */
@Composable
private fun StepTimer(startedAt: Long, minutes: Int) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) { while (true) { now = System.currentTimeMillis(); delay(1_000) } }
    val elapsed = ((now - startedAt) / 1000).coerceAtLeast(0)
    Text("Temps conseillé : $minutes min · écoulé %d:%02d".format(elapsed / 60, elapsed % 60),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun VocabularyStep(ui: RunUi, vm: LessonRunViewModel) {
    val speaker = rememberSpeaker()
    val card = ui.cards.getOrNull(ui.cardIndex)
    if (card == null) {
        Text(if (ui.cards.isEmpty()) "Aucun mot à réviser pour l'instant." else "Révision terminée : ${ui.cards.size} mot(s).", style = MaterialTheme.typography.bodyLarge)
        return
    }
    Text("${ui.cardIndex + 1} / ${ui.cards.size}", style = MaterialTheme.typography.labelMedium)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(card.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(card.ipa, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = { speaker.speak(card.term) }) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Écouter") }
            }
            if (ui.revealed) {
                Text(card.translationFr, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                Text("« ${card.example} »", fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
            }
        }
    }
    if (!ui.revealed) OutlinedButton(onClick = vm::reveal, modifier = Modifier.fillMaxWidth().testTag("card_reveal")) { Text("Afficher la réponse") }
    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RecallQuality.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { q -> OutlinedButton(onClick = { vm.grade(q) }, modifier = Modifier.weight(1f).testTag("grade_${q.name}")) { Text(q.labelFr, maxLines = 1) } }
            }
        }
    }
}

@Composable
private fun GrammarStep(ui: RunUi, vm: LessonRunViewModel) {
    val ex = ui.exercises.getOrNull(ui.exIndex)
    if (ex == null) {
        Text("Exercices terminés : ${ui.grammarCorrect} / ${ui.grammarAnswered} bonnes réponses.", style = MaterialTheme.typography.bodyLarge)
        return
    }
    Text("Exercice ${ui.exIndex + 1} / ${ui.exercises.size}", style = MaterialTheme.typography.labelMedium)
    GrammarExerciseCard(ex, ui.feedback, vm::submit, vm::nextExercise)
}

@Composable
private fun ConversationStep(step: LessonStep, opened: Boolean, open: () -> Unit) {
    Text(stepDescription(step), style = MaterialTheme.typography.bodyLarge)
    Text("Répondez en anglais, en phrases complètes. Le professeur pose une question à la fois ; les corrections arrivent en bilan.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (opened) Text("De retour ? Passez à l'étape suivante quand vous avez terminé.", style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("open_chat")) { Text(if (opened) "Rouvrir la conversation" else "Ouvrir la conversation") }
}

@Composable
private fun ReviewStep(ui: RunUi, step: LessonStep, openAssessment: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Bilan du cours", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Mots révisés : ${ui.cardsReviewed}")
            Text("Grammaire : ${ui.grammarCorrect} / ${ui.grammarAnswered} bonnes réponses")
        }
    }
    if (ui.mistakes.isNotEmpty()) {
        Text("À relire : vos erreurs les plus fréquentes", style = MaterialTheme.typography.titleSmall)
        ui.mistakes.forEach { m ->
            Column(Modifier.padding(vertical = 4.dp)) {
                Text("${m.original}  →  ${m.corrected}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(m.explanationFr, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (step.noteFr.isNotBlank()) {
        Text(step.noteFr, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = openAssessment) { Text("Refaire le test de positionnement") }
    }
}

@Composable
private fun Finished(ui: RunUi, onBack: () -> Unit) {
    Text("Cours terminé, bravo !", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("lesson_done"))
    Text("Vos résultats sont enregistrés. Mots révisés : ${ui.cardsReviewed} · Grammaire : ${ui.grammarCorrect}/${ui.grammarAnswered}.")
    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Retour") }
}
