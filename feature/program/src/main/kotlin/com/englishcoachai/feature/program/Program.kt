package com.englishcoachai.feature.program

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.data.LessonRepository
import com.englishcoachai.core.data.ProgramWeek
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.model.LessonStatus
import com.englishcoachai.core.model.LessonSummary
import com.englishcoachai.core.model.PlanPriorities
import com.englishcoachai.core.pedagogy.ProgramBlueprint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object ProgramRoute

@HiltViewModel
class ProgramViewModel @Inject constructor(
    assessments: AssessmentRepository, users: UserRepository, private val lessons: LessonRepository,
) : ViewModel() {
    val priorities = assessments.priorities.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val goals = users.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** null = chargement en cours (évite d'afficher « 0 / 0 » un instant). */
    val program = lessons.program.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    init { viewModelScope.launch { lessons.ensureLessons() } }
    fun extend() = viewModelScope.launch { lessons.extend() }
}

fun NavGraphBuilder.programScreen(openAssessment: () -> Unit, openLesson: (Long) -> Unit) {
    composable<ProgramRoute> {
        val vm: ProgramViewModel = hiltViewModel()
        val priorities by vm.priorities.collectAsStateWithLifecycle()
        val goals by vm.goals.collectAsStateWithLifecycle()
        val program by vm.program.collectAsStateWithLifecycle()
        program?.let { ProgramScreen(it, priorities, goals, openAssessment, openLesson, vm::extend) } ?: EcScreen("Mon programme") { }
    }
}

@Composable
fun ProgramScreen(
    weeks: List<ProgramWeek>, priorities: PlanPriorities?, goals: List<String>,
    openAssessment: () -> Unit, openLesson: (Long) -> Unit, extend: () -> Unit,
) {
    val all = weeks.flatMap { it.lessons }
    val done = all.count { it.status == LessonStatus.COMPLETED }
    val currentWeek = all.firstOrNull { it.status != LessonStatus.COMPLETED }?.week
    EcScreen("Mon programme") { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("$done / ${all.size} leçons terminées · parcours initial de ${ProgramBlueprint.INITIAL_WEEKS} semaines, extensible",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { PrioritiesCard(priorities, goals, openAssessment) }
            items(weeks, key = { it.week }) { w -> WeekCard(w, expandedByDefault = w.week == currentWeek, openLesson) }
            item {
                OutlinedButton(onClick = extend, modifier = Modifier.fillMaxWidth().testTag("extend_program")) {
                    Text("Prolonger de 4 semaines (ciblées sur vos priorités)")
                }
            }
        }
    }
}

@Composable
private fun PrioritiesCard(p: PlanPriorities?, goals: List<String>, openAssessment: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (p == null) {
                Text("Programme non personnalisé", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Passez le test de positionnement : les leçons seront régénérées selon votre niveau réel, à partir de la semaine où vous êtes rendu.",
                    style = MaterialTheme.typography.bodySmall)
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
private fun WeekCard(w: ProgramWeek, expandedByDefault: Boolean, openLesson: (Long) -> Unit) {
    var expanded by rememberSaveable(w.week) { mutableStateOf(expandedByDefault) }
    val blueprint = ProgramBlueprint.weeks.getOrNull(w.week - 1)
    val done = w.lessons.count { it.status == LessonStatus.COMPLETED }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(16.dp), verticalAlignment = Alignment.Top) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("S${w.week}", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(blueprint?.title ?: w.lessons.first().title.substringBefore(" — "), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(w.lessons.first().module.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    blueprint?.let { Text("Grammaire : ${it.grammarFocus}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Text("$done/${w.lessons.size}", style = MaterialTheme.typography.labelLarge)
            }
            if (expanded) w.lessons.forEach { LessonRow(it, openLesson) }
        }
    }
}

@Composable
private fun LessonRow(l: LessonSummary, openLesson: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { openLesson(l.id) }.padding(horizontal = 16.dp, vertical = 10.dp).testTag("lesson_${l.week}_${l.day}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            when (l.status) { LessonStatus.COMPLETED -> Icons.Filled.CheckCircle; LessonStatus.IN_PROGRESS -> Icons.Outlined.PlayCircle; else -> Icons.Outlined.RadioButtonUnchecked },
            contentDescription = when (l.status) { LessonStatus.COMPLETED -> "Terminée"; LessonStatus.IN_PROGRESS -> "En cours"; else -> "À faire" },
            tint = if (l.status == LessonStatus.COMPLETED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Jour ${l.day} · ${l.title.substringAfter(" — ")}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        LevelBadge(l.targetLevel)
    }
}
