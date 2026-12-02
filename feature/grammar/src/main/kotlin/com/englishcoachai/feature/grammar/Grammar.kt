package com.englishcoachai.feature.grammar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.data.ContentRepository
import com.englishcoachai.core.data.GrammarRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.EmptyState
import com.englishcoachai.core.designsystem.ExerciseFeedback
import com.englishcoachai.core.designsystem.GrammarExerciseCard
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.pedagogy.GrammarChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object GrammarRoute
@Serializable data class GrammarPracticeRoute(val topic: String)

@HiltViewModel
class GrammarViewModel @Inject constructor(content: ContentRepository, grammar: GrammarRepository) : ViewModel() {
    val topics = content.grammarTopics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val weak = MutableStateFlow<List<String>>(emptyList())
    init { viewModelScope.launch { weak.value = grammar.topicsWithOpenMistakes() } }
}

data class PracticeState(
    val loading: Boolean = true,
    val items: List<GrammarExercise> = emptyList(),
    val index: Int = 0,
    val feedback: ExerciseFeedback? = null,
    val correct: Int = 0,
) {
    val current get() = items.getOrNull(index)
}

/** Pratique d'un thème : sélection adaptative (exercices ratés en premier), erreurs enregistrées. */
@HiltViewModel
class GrammarPracticeViewModel @Inject constructor(
    saved: SavedStateHandle, private val grammar: GrammarRepository, private val clock: AppClock,
) : ViewModel() {
    val topic = saved.toRoute<GrammarPracticeRoute>().topic
    private val _state = MutableStateFlow(PracticeState())
    val state: StateFlow<PracticeState> = _state
    private var shownAt = clock.nowMillis()

    init { viewModelScope.launch { _state.value = PracticeState(false, grammar.practiceSet(topic, 6)); shownAt = clock.nowMillis() } }

    fun submit(answer: String) {
        val ex = _state.value.current ?: return
        val ok = GrammarChecker.isCorrect(ex, answer)
        _state.update { it.copy(feedback = ExerciseFeedback(ok, answer), correct = it.correct + if (ok) 1 else 0) }
        val seconds = ((clock.nowMillis() - shownAt) / 1000).toInt()
        viewModelScope.launch { grammar.recordAnswer(ex, answer, seconds) }
    }

    fun next() { _state.update { it.copy(index = it.index + 1, feedback = null) }; shownAt = clock.nowMillis() }
}

fun NavGraphBuilder.grammarScreen(onBack: () -> Unit, openTopic: (String) -> Unit) {
    composable<GrammarRoute> {
        val vm: GrammarViewModel = hiltViewModel()
        val topics by vm.topics.collectAsStateWithLifecycle()
        val weak by vm.weak.collectAsStateWithLifecycle()
        EcScreen("Grammaire", onBack = onBack) { pad ->
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Text("Choisissez un thème. Les exercices ratés reviennent jusqu'à ce qu'ils soient réussis, et alimentent vos leçons.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(topics, key = { it.topic }) { t ->
                    ListItem(
                        headlineContent = { Text(t.topic) },
                        supportingContent = { Text("${t.exerciseCount} exercices" + if (t.topic in weak) " · à revoir" else "") },
                        modifier = Modifier.fillMaxWidth().clickable { openTopic(t.topic) },
                    )
                }
                item { PhaseNotice(4, "Bibliothèque élargie par niveau et exercices générés par le professeur IA à partir de vos erreurs.") }
            }
        }
    }
    composable<GrammarPracticeRoute> {
        val vm: GrammarPracticeViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        EcScreen(vm.topic, onBack = onBack) { pad ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.items.isNotEmpty()) LinearProgressIndicator(progress = { s.index / s.items.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                val ex = s.current
                when {
                    s.loading -> Unit
                    ex != null -> GrammarExerciseCard(ex, s.feedback, vm::submit, vm::next)
                    else -> {
                        EmptyState(Icons.Outlined.TaskAlt, "Série terminée : ${s.correct} / ${s.items.size} bonnes réponses.")
                        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Terminer") }
                    }
                }
            }
        }
    }
}
