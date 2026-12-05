package com.englishcoachai.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.data.LessonRepository
import com.englishcoachai.core.data.ReportRepository
import androidx.compose.material.icons.outlined.FactCheck
import com.englishcoachai.core.model.LessonStatus
import com.englishcoachai.core.model.LessonSummary
import kotlinx.coroutines.launch
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.data.ProgressRepository
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.designsystem.StatTile
import com.englishcoachai.core.designsystem.formatDuration
import com.englishcoachai.core.model.DashboardStats
import com.englishcoachai.core.pedagogy.Consistency
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object DashboardRoute

data class DashboardUiState(
    val name: String = "",
    val stats: DashboardStats? = null,
    val consistency: Consistency? = null,
    val dailyGoalMinutes: Int = 30,
    val sessionMinutes: Int = 30,
    val hasPlacement: Boolean = true,
    val reassessmentDue: Boolean = false,
    val nextLesson: LessonSummary? = null,
    val weeklyDue: Boolean = false,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    users: UserRepository, progress: ProgressRepository, prefs: PreferencesRepository, assessments: AssessmentRepository,
    lessons: LessonRepository,
    reports: ReportRepository,
) : ViewModel() {
    init { viewModelScope.launch { lessons.ensureLessons() } }
    private val base = combine(users.profile, progress.dashboardStats, progress.consistency, prefs.preferences) { p, s, c, pr ->
        DashboardUiState(p?.displayName.orEmpty(), s, c, p?.dailyGoalMinutes ?: 30, pr.sessionMinutes)
    }
    val state: StateFlow<DashboardUiState> = combine(base, assessments.history, assessments.reassessmentDue, lessons.nextLesson) { b, hist, due, next ->
        b.copy(hasPlacement = hist.isNotEmpty(), reassessmentDue = due, nextLesson = next)
    }.let { flow -> combine(flow, reports.weeklyDue) { s, w -> s.copy(weeklyDue = w) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())
}

class DashboardActions(
    val openLesson: () -> Unit, val openReview: () -> Unit, val openTutor: () -> Unit,
    val openSimulations: () -> Unit, val openFinance: () -> Unit, val openSettings: () -> Unit, val openProgress: () -> Unit,
    val openAssessment: () -> Unit,
    val openWeekly: () -> Unit = {},
)

fun NavGraphBuilder.dashboardScreen(actions: DashboardActions) {
    composable<DashboardRoute> {
        val vm: DashboardViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        DashboardScreen(state, actions)
    }
}

@Composable
fun DashboardScreen(state: DashboardUiState, a: DashboardActions) {
    EcScreen(
        title = "Tableau de bord",
        actions = { IconButton(onClick = a.openSettings) { Icon(Icons.Outlined.AccountCircle, contentDescription = "Profil et paramètres") } },
    ) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (state.name.isBlank()) "Bonjour !" else "Bonjour, ${state.name} !", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            val stats = state.stats
            val todayMin = (stats?.todaySeconds ?: 0) / 60
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Objectif du jour", style = MaterialTheme.typography.labelLarge)
                    Text("$todayMin / ${state.dailyGoalMinutes} min", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(progress = { (todayMin / state.dailyGoalMinutes.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    state.nextLesson?.let { l ->
                        Text("Semaine ${l.week} · Jour ${l.day} — ${l.title.substringAfter(" — ")}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = a.openLesson, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(if (state.nextLesson?.status == LessonStatus.IN_PROGRESS) "  Reprendre le cours" else "  Cours du jour (${state.sessionMinutes} min)")
                    }
                }
            }
            if (!state.hasPlacement || state.reassessmentDue) {
                NavCard(
                    if (state.hasPlacement) "Réévaluation recommandée" else "Test de positionnement",
                    if (state.hasPlacement) "Votre dernier test date de plus de 4 semaines : mesurez vos progrès."
                    else "20 à 30 minutes pour mesurer vos 8 compétences et personnaliser le programme.",
                    Icons.Outlined.Quiz, a.openAssessment,
                )
            }
            if (state.weeklyDue) NavCard("Évaluation de la semaine", "8 questions, 5 minutes : vocabulaire et grammaire de la semaine.",
                Icons.Outlined.FactCheck, a.openWeekly)
            state.consistency?.let { c ->
                Text(consistencyMessage(c), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Cours réalisés", "${stats?.lessonsCompleted ?: 0}", Icons.Outlined.CheckCircle, Modifier.weight(1f))
                StatTile("Temps total", formatDuration(stats?.totalSeconds ?: 0), Icons.Outlined.Schedule, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Jours de pratique", "${stats?.practiceDays ?: 0}", Icons.Outlined.CalendarMonth, Modifier.weight(1f))
                StatTile("Mots appris · maîtrisés", "${stats?.wordsLearned ?: 0} · ${stats?.wordsMastered ?: 0}", Icons.Outlined.Translate, Modifier.weight(1f))
            }
            SectionTitle("Pour aujourd'hui")
            NavCard("Révision du vocabulaire", "Répétition espacée : les mots difficiles reviennent plus souvent", Icons.Outlined.Style, a.openReview,
                trailing = stats?.wordsDue?.takeIf { it > 0 }?.let { "$it dus" })
            NavCard("Professeur IA", "Conversation guidée, une question à la fois", Icons.Outlined.Chat, a.openTutor)
            NavCard("Simulations professionnelles", "Clients hypothécaires et réunions", Icons.Outlined.Work, a.openSimulations)
            NavCard("Finance et hypothèques", "Vocabulaire financier canadien", Icons.Outlined.AccountBalance, a.openFinance)
        }
    }
}

/** Message de régularité bienveillant : met en avant ce qui a été fait, jamais ce qui a été manqué. */
fun consistencyMessage(c: Consistency): String = when {
    c.daysPracticedLast7 == 0 -> "Chaque séance compte. Une courte pratique aujourd'hui est un excellent départ."
    c.daysPracticedLast7 >= 5 -> "Superbe constance : ${c.daysPracticedLast7} jours de pratique sur les 7 derniers."
    else -> "${c.daysPracticedLast7} jour${if (c.daysPracticedLast7 > 1) "s" else ""} de pratique sur les 7 derniers. Continuez à votre rythme."
}
