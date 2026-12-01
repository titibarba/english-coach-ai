package com.englishcoachai.feature.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.SessionPlan
import com.englishcoachai.core.pedagogy.SessionPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object LessonRoute

@HiltViewModel
class LessonViewModel @Inject constructor(private val prefs: PreferencesRepository) : ViewModel() {
    val plan: StateFlow<SessionPlan> = prefs.preferences.map { SessionPlanner.plan(it.sessionMinutes) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionPlanner.plan(30))

    fun setDuration(minutes: Int) = viewModelScope.launch { prefs.setSessionMinutes(minutes) }
}

fun NavGraphBuilder.lessonScreen(onBack: () -> Unit, openSegment: (SegmentType) -> Unit) {
    composable<LessonRoute> {
        val vm: LessonViewModel = hiltViewModel()
        val plan by vm.plan.collectAsStateWithLifecycle()
        LessonScreen(plan, vm::setDuration, onBack, openSegment)
    }
}

@Composable
fun LessonScreen(plan: SessionPlan, onDuration: (Int) -> Unit, onBack: () -> Unit, openSegment: (SegmentType) -> Unit) {
    EcScreen("Cours du jour", onBack = onBack) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Durée de la séance")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SessionPlanner.PRESET_DURATIONS.forEach { m ->
                    FilterChip(selected = plan.totalMinutes == m, onClick = { onDuration(m) }, label = { Text("$m min") })
                }
            }
            SectionTitle("Déroulement")
            plan.segments.forEachIndexed { i, s ->
                NavCard("${i + 1}. ${s.type.labelFr}", segmentHint(s.type), segmentIcon(s.type), { openSegment(s.type) }, trailing = "${s.minutes} min")
            }
            Text("Touchez une étape pour la pratiquer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PhaseNotice(3, "Cours guidé enchaînant les étapes avec minuterie, reprise d'un cours interrompu et enregistrement automatique des résultats.")
        }
    }
}

private fun segmentIcon(t: SegmentType) = when (t) {
    SegmentType.VOCABULARY -> Icons.Outlined.Style
    SegmentType.CONVERSATION -> Icons.Outlined.Chat
    SegmentType.GRAMMAR -> Icons.Outlined.Rule
    SegmentType.PROFESSIONAL -> Icons.Outlined.Work
    SegmentType.REVIEW -> Icons.Outlined.FactCheck
}

private fun segmentHint(t: SegmentType) = when (t) {
    SegmentType.VOCABULARY -> "Révision espacée des mots du jour"
    SegmentType.CONVERSATION -> "Échange avec le professeur, en anglais"
    SegmentType.GRAMMAR -> "Point de grammaire ciblé"
    SegmentType.PROFESSIONAL -> "Mise en situation professionnelle"
    SegmentType.REVIEW -> "Bilan, erreurs récurrentes et progression"
}
