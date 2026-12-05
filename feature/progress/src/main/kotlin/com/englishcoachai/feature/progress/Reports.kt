package com.englishcoachai.feature.progress

import com.englishcoachai.core.designsystem.ChipRow
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.englishcoachai.core.data.GrammarRepository
import com.englishcoachai.core.data.QuizQuestion
import com.englishcoachai.core.data.ReportRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.EmptyState
import com.englishcoachai.core.designsystem.ExerciseFeedback
import com.englishcoachai.core.designsystem.GrammarExerciseCard
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.model.PeriodReport
import com.englishcoachai.core.pedagogy.GrammarChecker
import com.englishcoachai.core.pedagogy.ReportBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

@Serializable data object WeeklyReviewRoute
@Serializable data class ReportRoute(val monthly: Boolean)

// ---------- Évaluation hebdomadaire ----------

data class QuizState(
    val loading: Boolean = true,
    val questions: List<QuizQuestion> = emptyList(),
    val index: Int = 0,
    val vocabAnswer: Int? = null,
    val grammarFeedback: ExerciseFeedback? = null,
    val vocabCorrect: Int = 0,
    val grammarCorrect: Int = 0,
    val saved: Boolean = false,
) {
    val current get() = questions.getOrNull(index)
    val finished get() = !loading && current == null
}

@HiltViewModel
class WeeklyReviewViewModel @Inject constructor(
    private val reports: ReportRepository, private val grammar: GrammarRepository, private val clock: AppClock,
) : ViewModel() {
    private val _s = MutableStateFlow(QuizState())
    val state: StateFlow<QuizState> = _s
    private val startedAt = clock.nowMillis()

    init { viewModelScope.launch { _s.value = QuizState(loading = false, questions = reports.buildWeeklyQuiz()) } }

    fun answerVocab(i: Int) {
        val q = _s.value.current as? QuizQuestion.Vocabulary ?: return
        if (_s.value.vocabAnswer != null) return
        _s.update { it.copy(vocabAnswer = i, vocabCorrect = it.vocabCorrect + if (i == q.answerIndex) 1 else 0) }
    }

    fun answerGrammar(answer: String) {
        val q = _s.value.current as? QuizQuestion.Grammar ?: return
        val ok = GrammarChecker.isCorrect(q.exercise, answer)
        _s.update { it.copy(grammarFeedback = ExerciseFeedback(ok, answer), grammarCorrect = it.grammarCorrect + if (ok) 1 else 0) }
        viewModelScope.launch { grammar.recordAnswer(q.exercise, answer, 20) }
    }

    fun next() {
        _s.update { it.copy(index = it.index + 1, vocabAnswer = null, grammarFeedback = null) }
        val s = _s.value
        if (s.finished && !s.saved) {
            _s.update { it.copy(saved = true) }
            val v = s.questions.count { it is QuizQuestion.Vocabulary }
            viewModelScope.launch { reports.saveWeekly(s.vocabCorrect, v, s.grammarCorrect, s.questions.size - v, ((clock.nowMillis() - startedAt) / 1000).toInt()) }
        }
    }
}

@Composable
private fun WeeklyReviewScreen(s: QuizState, vm: WeeklyReviewViewModel, onBack: () -> Unit, openReport: () -> Unit) {
    EcScreen("Évaluation de la semaine", onBack = onBack) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (s.loading) return@Column
            if (s.questions.isNotEmpty()) LinearProgressIndicator(progress = { s.index / s.questions.size.toFloat() }, modifier = Modifier.fillMaxWidth())
            when (val q = s.current) {
                null -> {
                    val total = s.vocabCorrect + s.grammarCorrect
                    EmptyState(Icons.Outlined.TaskAlt, "Évaluation terminée : $total / ${s.questions.size}. Vocabulaire ${s.vocabCorrect}/4 · grammaire ${s.grammarCorrect}/4.")
                    Text("Les erreurs de grammaire rejoignent vos points à retravailler ; elles reviendront dans vos prochains cours.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("weekly_done"))
                    Button(onClick = openReport, modifier = Modifier.fillMaxWidth()) { Text("Voir le bilan de la semaine") }
                }
                is QuizQuestion.Vocabulary -> {
                    Text("Question ${s.index + 1} / ${s.questions.size} · vocabulaire", style = MaterialTheme.typography.labelLarge)
                    Text("Que signifie « ${q.term} » ?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    q.options.forEachIndexed { i, o ->
                        val label = when {
                            s.vocabAnswer == null -> o
                            i == q.answerIndex -> "✓ $o"
                            i == s.vocabAnswer -> "✗ $o"
                            else -> o
                        }
                        OutlinedButton(onClick = { vm.answerVocab(i) }, enabled = s.vocabAnswer == null, modifier = Modifier.fillMaxWidth().testTag("quiz_v_$i")) { Text(label) }
                    }
                    if (s.vocabAnswer != null) Button(onClick = vm::next, modifier = Modifier.fillMaxWidth().testTag("quiz_next")) { Text("Suivant") }
                }
                is QuizQuestion.Grammar -> {
                    Text("Question ${s.index + 1} / ${s.questions.size} · grammaire", style = MaterialTheme.typography.labelLarge)
                    GrammarExerciseCard(q.exercise, s.grammarFeedback, vm::answerGrammar, vm::next)
                }
            }
        }
    }
}

// ---------- Rapports ----------

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportViewModel @Inject constructor(saved: SavedStateHandle, private val reports: ReportRepository) : ViewModel() {
    val monthly = saved.toRoute<ReportRoute>().monthly
    private val today = LocalDate.ofEpochDay(reports.today())
    /** 0 = période en cours, 1 = précédente, etc. */
    val offset = MutableStateFlow(0)
    val report: StateFlow<PeriodReport?> = offset.flatMapLatest { o -> reports.report(bounds(o).first, bounds(o).second) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun bounds(o: Int): Pair<Long, Long> = if (monthly) {
        val m = today.minusMonths(o.toLong()); ReportBuilder.monthBounds(m.year, m.monthValue).let { (a, b) -> a to minOf(b, today.toEpochDay()) }
    } else {
        val (a, b) = ReportBuilder.weekBounds(today.toEpochDay()); (a - 7L * o) to (if (o == 0) b else a - 7L * o + 6)
    }

    fun title(o: Int): String = if (monthly) "Rapport mensuel · " + today.minusMonths(o.toLong()).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.CANADA_FRENCH))
    else if (o == 0) "Bilan de la semaine" else "Bilan de la semaine du " + LocalDate.ofEpochDay(bounds(o).first).format(DateTimeFormatter.ofPattern("d MMMM", Locale.CANADA_FRENCH))
}

@Composable
private fun ReportScreen(vm: ReportViewModel, onBack: () -> Unit) {
    val r by vm.report.collectAsStateWithLifecycle()
    val o by vm.offset.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val title = vm.title(o)
    EcScreen(if (vm.monthly) "Rapport mensuel" else "Bilan de la semaine", onBack = onBack, actions = {
        IconButton(onClick = {
            r?.let { rep ->
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, ReportBuilder.toText(title, rep)) }
                context.startActivity(Intent.createChooser(send, "Partager le rapport"))
            }
        }) { Icon(Icons.Outlined.Share, "Partager le rapport") }
    }) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChipRow {
                (0..2).forEach { i ->
                    FilterChip(o == i, { vm.offset.value = i }, {
                        Text(if (i == 0) (if (vm.monthly) "Ce mois-ci" else "Cette semaine") else if (vm.monthly) "−$i mois" else "−$i sem.", maxLines = 1)
                    })
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("report_title"))
            val rep = r ?: return@Column
            ReportCard(rep)
            if (rep.topMistakes.isNotEmpty()) {
                SectionTitle("Erreurs à travailler")
                rep.topMistakes.forEach { m -> Text("${m.original} → ${m.corrected} · ${m.occurrences} fois", style = MaterialTheme.typography.bodySmall) }
            }
            Text("Les comparaisons portent sur la période précédente de même durée. Aucun niveau n'est déduit de ces chiffres.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReportCard(r: PeriodReport) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            fun pct(v: Float?) = v?.let { "${(it * 100).roundToInt()} %" } ?: "—"
            Line("Temps d'apprentissage", "${ReportBuilder.minutes(r.totalSeconds)} min",
                ReportBuilder.trend(ReportBuilder.minutes(r.totalSeconds).toFloat(), ReportBuilder.minutes(r.previousTotalSeconds).toFloat(), " min"))
            Line("Jours de pratique", "${r.daysPracticed}", ReportBuilder.trend(r.daysPracticed.toFloat(), r.previousDaysPracticed.toFloat()))
            Line("Cours terminés", "${r.lessonsCompleted}", null)
            Line("Mots révisés", "${r.wordsReviewed}", null)
            Line("Conversation", "${ReportBuilder.minutes(r.conversationSeconds)} min", null)
            Line("Note de conversation (IA)", r.conversationScore?.let { "%.1f / 5".format(Locale.CANADA_FRENCH, it) } ?: "—",
                ReportBuilder.trend(r.conversationScore, r.previousConversationScore))
            Line("Compréhension orale", pct(r.listeningAverage), ReportBuilder.trend(r.listeningAverage?.times(100), r.previousListeningAverage?.times(100), " pts"))
            Line("Intelligibilité (voix)", pct(r.pronunciationAverage), null)
            Line("Évaluation hebdomadaire", pct(r.weeklyQuizScore), null)
        }
    }
}

@Composable
private fun Line(label: String, value: String, trend: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Column(horizontalAlignment = Alignment.End) {
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            trend?.takeIf { it != "—" }?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

fun NavGraphBuilder.reportScreens(onBack: () -> Unit, openWeeklyReport: () -> Unit) {
    composable<WeeklyReviewRoute> {
        val vm: WeeklyReviewViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        WeeklyReviewScreen(s, vm, onBack, openWeeklyReport)
    }
    composable<ReportRoute> { ReportScreen(hiltViewModel(), onBack) }
}
