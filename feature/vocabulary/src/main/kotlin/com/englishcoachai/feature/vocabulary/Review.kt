package com.englishcoachai.feature.vocabulary

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.englishcoachai.core.data.VocabularyRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.EmptyState
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.model.VocabularyCategory
import com.englishcoachai.core.model.VocabularyItem
import com.englishcoachai.core.pedagogy.RecallQuality
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data class VocabularyReviewRoute(val category: String? = null, val listId: Long = -1)

data class ReviewUiState(
    val loading: Boolean = true,
    val queue: List<VocabularyItem> = emptyList(),
    val index: Int = 0,
    val revealed: Boolean = false,
    val reviewed: Int = 0,
) {
    val current: VocabularyItem? get() = queue.getOrNull(index)
    val finished: Boolean get() = !loading && current == null
}

@HiltViewModel
class ReviewViewModel @Inject constructor(savedState: SavedStateHandle, private val repo: VocabularyRepository) : ViewModel() {
    private val route = savedState.toRoute<VocabularyReviewRoute>()
    private val category = route.category?.let { runCatching { VocabularyCategory.valueOf(it) }.getOrNull() }
    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state

    init {
        viewModelScope.launch {
            val queue = if (route.listId > 0) repo.reviewQueueForList(route.listId, SESSION_SIZE) else repo.reviewQueue(SESSION_SIZE, category)
            _state.value = ReviewUiState(loading = false, queue = queue)
        }
    }

    fun reveal() = _state.update { it.copy(revealed = true) }

    fun grade(q: RecallQuality) {
        val item = _state.value.current ?: return
        _state.update { it.copy(index = it.index + 1, revealed = false, reviewed = it.reviewed + 1) }
        viewModelScope.launch { repo.review(item.id, q) }
    }

    private companion object { const val SESSION_SIZE = 15 }
}

internal fun NavGraphBuilder.reviewScreen(onBack: () -> Unit) {
    composable<VocabularyReviewRoute> {
        val vm: ReviewViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        ReviewScreen(s, vm::reveal, vm::grade, onBack)
    }
}

@Composable
fun ReviewScreen(s: ReviewUiState, onReveal: () -> Unit, onGrade: (RecallQuality) -> Unit, onBack: () -> Unit) {
    val speaker = rememberSpeaker()
    EcScreen("Révision", onBack = onBack) { pad ->
        Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (s.queue.isNotEmpty()) LinearProgressIndicator(progress = { s.index / s.queue.size.toFloat() }, modifier = Modifier.fillMaxWidth())
            when {
                s.loading -> Unit
                s.finished -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    EmptyState(Icons.Outlined.TaskAlt, if (s.reviewed == 0) "Rien à réviser pour le moment. Revenez plus tard !" else "Séance terminée : ${s.reviewed} mot(s) révisé(s). Bravo !")
                    Button(onClick = onBack) { Text("Terminer") }
                }
                else -> {
                    val item = s.current!!
                    AnimatedContent(item.id, label = "card") { _ ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.ipa, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    IconButton(onClick = { speaker.speak(item.term) }) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Écouter") }
                                }
                                if (s.revealed) {
                                    Text(item.translationFr, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                                    Text(item.definition, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                                    Text("« ${item.example} »", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                    if (!s.revealed) Button(onClick = onReveal, modifier = Modifier.fillMaxWidth()) { Text("Afficher la réponse") }
                    else {
                        Text("Dans quelle mesure vous en souveniez-vous ?", style = MaterialTheme.typography.bodyMedium)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            RecallQuality.entries.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { q -> OutlinedButton(onClick = { onGrade(q) }, modifier = Modifier.weight(1f).testTag("grade_${q.name}")) { Text(q.labelFr, maxLines = 1) } }
                                }
                            }
                        }
                    }
                    Text("${s.index + 1} / ${s.queue.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
