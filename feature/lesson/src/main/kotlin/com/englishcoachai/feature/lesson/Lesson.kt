package com.englishcoachai.feature.lesson

import com.englishcoachai.core.designsystem.ChipRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.LessonRepository
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.model.LessonDetail
import com.englishcoachai.core.model.LessonStatus
import com.englishcoachai.core.model.LessonStep
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.pedagogy.LessonTiming
import com.englishcoachai.core.pedagogy.SessionPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object LessonRoute

data class LessonOverview(val detail: LessonDetail? = null, val minutes: Int = 30, val loading: Boolean = true)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LessonViewModel @Inject constructor(private val prefs: PreferencesRepository, private val lessons: LessonRepository) : ViewModel() {
    val state: StateFlow<LessonOverview> = combine(
        lessons.nextLesson.flatMapLatest { s -> flow { emit(s?.let { lessons.detail(it.id) }) } },
        prefs.preferences,
    ) { d, p -> LessonOverview(d, p.sessionMinutes, loading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LessonOverview())

    init { viewModelScope.launch { lessons.ensureLessons() } }

    fun setDuration(minutes: Int) = viewModelScope.launch { prefs.setSessionMinutes(minutes) }
}

fun NavGraphBuilder.lessonScreens(
    onBack: () -> Unit,
    openRun: (Long) -> Unit,
    openChat: (mode: String, scenarioId: Long) -> Unit,
    openAssessment: () -> Unit,
) {
    composable<LessonRoute> {
        val vm: LessonViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        LessonOverviewScreen(s, vm::setDuration, onBack, openRun)
    }
    lessonRunScreen(onBack, openChat, openAssessment)
}

internal fun segmentIcon(t: SegmentType) = when (t) {
    SegmentType.VOCABULARY -> Icons.Outlined.Style
    SegmentType.CONVERSATION -> Icons.Outlined.Chat
    SegmentType.GRAMMAR -> Icons.Outlined.Rule
    SegmentType.PROFESSIONAL -> Icons.Outlined.Work
    SegmentType.REVIEW -> Icons.Outlined.FactCheck
}

internal fun stepDescription(s: LessonStep): String = when (s.type) {
    SegmentType.VOCABULARY -> "Révision espacée" + (s.vocabularyCategory?.let { " · ${it.labelFr}" } ?: "")
    SegmentType.CONVERSATION -> (s.tutorMode?.labelFr ?: "Conversation") + if (s.noteFr.isNotBlank()) " · ${s.noteFr}" else ""
    SegmentType.GRAMMAR -> "Exercices · ${s.grammarTopic}"
    SegmentType.PROFESSIONAL -> s.noteFr.ifBlank { s.tutorMode?.labelFr ?: "Mise en situation" }
    SegmentType.REVIEW -> "Bilan du cours et erreurs récurrentes"
}

@Composable
fun LessonOverviewScreen(s: LessonOverview, onDuration: (Int) -> Unit, onBack: () -> Unit, openRun: (Long) -> Unit) {
    EcScreen("Cours du jour", onBack = onBack) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val d = s.detail
            if (s.loading) return@Column
            if (d == null) {
                Text("Votre programme est terminé. Prolongez-le depuis « Mon programme » ou refaites le test de positionnement.")
                return@Column
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Semaine ${d.summary.week} · Jour ${d.summary.day}  ", style = MaterialTheme.typography.labelLarge)
                        LevelBadge(d.summary.targetLevel)
                    }
                    Text(d.summary.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(d.summary.module.labelFr, style = MaterialTheme.typography.bodySmall)
                }
            }
            SectionTitle("Durée de la séance")
            ChipRow {
                SessionPlanner.PRESET_DURATIONS.forEach { m -> FilterChip(s.minutes == m, { onDuration(m) }, { Text("$m min") }) }
            }
            SectionTitle("Déroulement")
            LessonTiming.steps(d.steps, s.minutes).forEachIndexed { i, (step, min) ->
                ListItem(
                    leadingContent = { Icon(segmentIcon(step.type), null) },
                    headlineContent = { Text("${i + 1}. ${step.type.labelFr}") },
                    supportingContent = { Text(stepDescription(step)) },
                    trailingContent = { Text("$min min") },
                )
            }
            val resume = d.summary.status == LessonStatus.IN_PROGRESS
            Button(onClick = { openRun(d.summary.id) }, modifier = Modifier.fillMaxWidth().testTag("lesson_start")) {
                Text(if (resume) "Reprendre le cours" else "Commencer le cours")
            }
            Text("Le cours est enregistré à chaque étape : vous pouvez l'interrompre et le reprendre plus tard.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
