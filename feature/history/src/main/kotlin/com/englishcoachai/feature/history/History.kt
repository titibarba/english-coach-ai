package com.englishcoachai.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.ConversationRepository
import com.englishcoachai.core.data.ProgressRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.EmptyState
import com.englishcoachai.core.model.ConversationSummary
import com.englishcoachai.core.model.UserMistake
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

@Serializable data object HistoryRoute

@HiltViewModel
class HistoryViewModel @Inject constructor(private val conversations: ConversationRepository, progress: ProgressRepository) : ViewModel() {
    val sessions = conversations.summaries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val mistakes = progress.recurringMistakes(50).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun delete(id: Long) = viewModelScope.launch { conversations.delete(id) }
}

fun NavGraphBuilder.historyScreen(onBack: () -> Unit, openSession: (ConversationSummary) -> Unit) {
    composable<HistoryRoute> {
        val vm: HistoryViewModel = hiltViewModel()
        val sessions by vm.sessions.collectAsStateWithLifecycle()
        val mistakes by vm.mistakes.collectAsStateWithLifecycle()
        HistoryScreen(sessions, mistakes, openSession, vm::delete, onBack)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(sessions: List<ConversationSummary>, mistakes: List<UserMistake>, open: (ConversationSummary) -> Unit, delete: (Long) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    EcScreen("Historique", onBack = onBack) { pad ->
        Column {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Conversations") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Erreurs récurrentes") })
            }
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tab == 0) {
                    if (sessions.isEmpty()) item { EmptyState(Icons.Outlined.Forum, "Aucune conversation pour le moment.") }
                    items(sessions, key = { it.id }) { s ->
                        ListItem(
                            headlineContent = { Text(s.title) },
                            supportingContent = { Text("${fmt.format(Date(s.startedAtMillis))} · ${s.messageCount} messages") },
                            trailingContent = { IconButton(onClick = { pendingDelete = s.id }) { Icon(Icons.Outlined.Delete, "Supprimer la conversation") } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = { open(s) }) { Text("Reprendre") }
                    }
                } else {
                    if (mistakes.isEmpty()) item { EmptyState(Icons.Outlined.Spellcheck, "Aucune erreur enregistrée. Les corrections du professeur IA apparaîtront ici.") }
                    items(mistakes, key = { it.id }) { MistakeCard(it) }
                }
            }
        }
    }
    pendingDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Supprimer cette conversation ?") },
            text = { Text("Les messages seront définitivement supprimés de l'appareil.") },
            confirmButton = { TextButton(onClick = { delete(id); pendingDelete = null }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun MistakeCard(m: UserMistake) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${m.category.labelFr} · ${m.occurrences} fois", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Text(m.original, style = MaterialTheme.typography.bodyMedium)
            Text(m.corrected, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(m.explanationFr, style = MaterialTheme.typography.bodySmall)
            m.naturalAlternative?.let { Text("Plus naturel : $it", style = MaterialTheme.typography.bodySmall) }
            m.practiceSentence?.let { Text("À pratiquer : $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
