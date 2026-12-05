package com.englishcoachai.feature.progress

import com.englishcoachai.core.designsystem.ChipRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.data.ConversationRepository
import com.englishcoachai.core.data.ListeningRepository
import com.englishcoachai.core.data.PronunciationRepository
import com.englishcoachai.core.model.VoiceStats
import com.englishcoachai.core.data.ChartPeriod
import com.englishcoachai.core.model.AssessmentSummary
import androidx.compose.material3.OutlinedButton
import com.englishcoachai.core.data.ProgressRepository
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.designsystem.BarChart
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.designsystem.bucket
import com.englishcoachai.core.designsystem.formatDuration
import com.englishcoachai.core.model.DailyActivity
import com.englishcoachai.core.model.SkillLevel
import com.englishcoachai.core.pedagogy.Consistency
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@Serializable data object ProgressRoute

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    progress: ProgressRepository, users: UserRepository, assessments: AssessmentRepository, pronunciation: PronunciationRepository,
    conversations: ConversationRepository, listening: ListeningRepository,
) : ViewModel() {
    val voice = pronunciation.stats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val conversationScores = conversations.scores.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val listeningResults = listening.results.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history = assessments.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val period = MutableStateFlow(ChartPeriod.WEEK)
    val series = period.flatMapLatest { progress.series(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val consistency = progress.consistency.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val skills = users.skillLevels.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

fun NavGraphBuilder.progressScreen(openHistory: () -> Unit, openAssessment: () -> Unit, openWeekly: () -> Unit, openReport: (Boolean) -> Unit) {
    composable<ProgressRoute> {
        val vm: ProgressViewModel = hiltViewModel()
        val period by vm.period.collectAsStateWithLifecycle()
        val series by vm.series.collectAsStateWithLifecycle()
        val consistency by vm.consistency.collectAsStateWithLifecycle()
        val skills by vm.skills.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()
        val voice by vm.voice.collectAsStateWithLifecycle()
        val conv by vm.conversationScores.collectAsStateWithLifecycle()
        val lis by vm.listeningResults.collectAsStateWithLifecycle()
        ProgressScreen(period, { vm.period.value = it }, series, consistency, skills, history, voice, openHistory, openAssessment,
            extra = { ProgressExtras(conv, lis, openWeekly, openReport) })
    }
}

private val dayFmt = DateTimeFormatter.ofPattern("d MMM", Locale.CANADA_FRENCH)

@Composable
fun ProgressScreen(
    period: ChartPeriod, onPeriod: (ChartPeriod) -> Unit, series: List<DailyActivity>, consistency: Consistency?,
    skills: List<SkillLevel>, history: List<AssessmentSummary>, voice: VoiceStats?, openHistory: () -> Unit, openAssessment: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    EcScreen("Progression", actions = { IconButton(onClick = openHistory) { Icon(Icons.Outlined.History, "Historique") } }) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChipRow {
                ChartPeriod.entries.forEach { p -> FilterChip(p == period, { onPeriod(p) }, { Text(p.labelFr) }) }
            }
            val totalSec = series.sumOf { it.secondsSpent.toLong() }
            val minutes = series.map { it.secondsSpent / 60f }
            val grouped = when (period) { ChartPeriod.QUARTER -> bucket(minutes, 7); ChartPeriod.YEAR -> bucket(minutes, 30); else -> minutes }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Temps d'apprentissage : ${formatDuration(totalSec)}", style = MaterialTheme.typography.titleSmall)
                    Text(when (period) { ChartPeriod.QUARTER -> "Minutes par semaine"; ChartPeriod.YEAR -> "Minutes par mois (30 j)"; else -> "Minutes par jour" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BarChart(
                        grouped,
                        startLabel = series.firstOrNull()?.let { LocalDate.ofEpochDay(it.epochDay).format(dayFmt) } ?: "",
                        endLabel = "Aujourd'hui",
                        summary = "Histogramme : ${formatDuration(totalSec)} sur ${period.labelFr}",
                    )
                    Text("Mots révisés : ${series.sumOf { it.wordsReviewed }} · Conversation : ${formatDuration(series.sumOf { it.conversationSeconds.toLong() })}",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            extra()
            consistency?.let {
                SectionTitle("Régularité")
                Text("${it.daysPracticedLast7} jour(s) sur 7 · ${it.daysPracticedLast30} jour(s) sur 30 · meilleure série : ${it.longestStreak} jour(s)",
                    style = MaterialTheme.typography.bodyMedium)
            }
            SectionTitle("Niveau estimé par compétence (CECRL)")
            skills.forEach { s ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.skill.labelFr, style = MaterialTheme.typography.bodyMedium)
                        s.method?.let { Text(it.labelFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    LevelBadge(s.level)
                }
            }
            Text("Les niveaux proviennent uniquement de vos évaluations ; aucun niveau n'est attribué sans mesure.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle("Indicateurs vocaux mesurés")
            if (voice == null || voice.attempts == 0) {
                Text("Faites quelques exercices de prononciation pour mesurer votre intelligibilité et votre débit.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Sur vos ${voice.attempts} dernières lectures : intelligibilité ${voice.averageMatch?.let { "${(it * 100).toInt()} %" } ?: "—"} · " +
                    "débit ${voice.averageWordsPerMinute?.let { "${it.toInt()} mots/min" } ?: "—"} · pauses ${voice.averagePauses?.let { "%.1f".format(it) } ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium)
            }
            Text("Ces mesures (mots reconnus, débit, pauses) ne sont pas converties en niveau CECRL : l'expression orale, la prononciation " +
                "et la fluidité restent auto-évaluées dans votre profil.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = openAssessment, modifier = Modifier.fillMaxWidth()) {
                Text(if (history.isEmpty()) "Passer le test de positionnement" else "Refaire l'évaluation")
            }
            if (history.isNotEmpty()) {
                SectionTitle("Historique des évaluations")
                history.forEach { h ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(java.text.DateFormat.getDateInstance().format(java.util.Date(h.completedAtMillis)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("Niveau de travail  ", style = MaterialTheme.typography.labelSmall)
                        LevelBadge(h.workingLevel)
                    }
                }
            }

        }
    }
}

@Composable
private fun ProgressExtras(
    conv: List<com.englishcoachai.core.model.ConversationScore>, lis: List<com.englishcoachai.core.model.ListeningResult>,
    openWeekly: () -> Unit, openReport: (Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { openReport(false) }, modifier = Modifier.weight(1f).testTag("open_weekly_report")) { Text("Bilan semaine", maxLines = 1) }
        OutlinedButton(onClick = { openReport(true) }, modifier = Modifier.weight(1f).testTag("open_monthly_report")) { Text("Rapport mensuel", maxLines = 1) }
    }
    OutlinedButton(onClick = openWeekly, modifier = Modifier.fillMaxWidth()) { Text("Faire l'évaluation de la semaine") }
    SectionTitle("Progression en conversation")
    if (conv.isEmpty()) Text("Touchez « Évaluer » à la fin d'une conversation avec le professeur IA pour suivre votre progression.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else BarChart(conv.takeLast(12).map { it.average }, "Il y a ${conv.takeLast(12).size} séances", "Dernière",
        "Notes de conversation : dernière ${"%.1f".format(conv.last().average)} sur 5")
    SectionTitle("Progression en compréhension orale")
    if (lis.isEmpty()) Text("Faites quelques exercices d'écoute pour suivre votre progression.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else BarChart(lis.takeLast(12).map { it.score }, "Il y a ${lis.takeLast(12).size} écoutes", "Dernière",
        "Scores d'écoute : dernier ${(lis.last().score * 100).toInt()} %")
}
