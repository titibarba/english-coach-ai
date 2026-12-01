package com.englishcoachai.feature.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.compose.material3.Button
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.model.PlanPriorities
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.pedagogy.ProgramBlueprint
import com.englishcoachai.core.pedagogy.WeekPlan
import kotlinx.serialization.Serializable

@Serializable data object ProgramRoute

@HiltViewModel
class ProgramViewModel @Inject constructor(assessments: AssessmentRepository, users: UserRepository) : ViewModel() {
    val priorities = assessments.priorities.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val goals = users.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

fun NavGraphBuilder.programScreen(openAssessment: () -> Unit) {
    composable<ProgramRoute> {
        val vm: ProgramViewModel = hiltViewModel()
        val priorities by vm.priorities.collectAsStateWithLifecycle()
        val goals by vm.goals.collectAsStateWithLifecycle()
        ProgramScreen(ProgramBlueprint.weeks, priorities, goals, openAssessment)
    }
}

@Composable
private fun PrioritiesCard(p: PlanPriorities?, goals: List<String>, openAssessment: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (p == null) {
                Text("Programme non personnalisé", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Passez le test de positionnement pour adapter le programme à votre niveau réel.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = openAssessment) { Text("Passer le test") }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Niveau de travail  ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    LevelBadge(p.workingLevel)
                }
                Text("Priorités : " + p.focusSkills.joinToString(" · ") { it.labelFr }, style = MaterialTheme.typography.bodyMedium)
                if (p.weakGrammarTopics.isNotEmpty()) Text("Grammaire à consolider : " + p.weakGrammarTopics.joinToString(", "), style = MaterialTheme.typography.bodySmall)
            }
            if (goals.isNotEmpty()) Text("Vos objectifs : " + goals.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ProgramScreen(weeks: List<WeekPlan>, priorities: PlanPriorities?, goals: List<String>, openAssessment: () -> Unit) {
    EcScreen("Mon programme") { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Programme initial de ${ProgramBlueprint.INITIAL_WEEKS} semaines · 30 min/jour · 5 jours/semaine",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { PrioritiesCard(priorities, goals, openAssessment) }
            item {
                PhaseNotice(3, "Génération des leçons quotidiennes à partir de ces priorités et de vos erreurs récurrentes, " +
                    "et prolongation du parcours selon vos résultats.")
            }
            item { ModuleLegend() }
            items(weeks, key = { it.week }) { WeekCard(it) }
        }
    }
}

@Composable
private fun ModuleLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LearningModule.entries.forEachIndexed { i, m ->
            Text("Module ${i + 1} · ${m.labelFr} — ${m.description}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WeekCard(w: WeekPlan) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Text("S${w.week}", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(w.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(w.primaryModule.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text(w.topics.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                Text("Grammaire : ${w.grammarFocus}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
