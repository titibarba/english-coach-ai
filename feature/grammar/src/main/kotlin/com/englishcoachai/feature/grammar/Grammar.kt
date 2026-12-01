package com.englishcoachai.feature.grammar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.ContentRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.PhaseNotice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object GrammarRoute

@HiltViewModel
class GrammarViewModel @Inject constructor(content: ContentRepository) : ViewModel() {
    val topics = content.grammarTopics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

fun NavGraphBuilder.grammarScreen(onBack: () -> Unit) {
    composable<GrammarRoute> {
        val vm: GrammarViewModel = hiltViewModel()
        val topics by vm.topics.collectAsStateWithLifecycle()
        EcScreen("Grammaire", onBack = onBack) { pad ->
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item { PhaseNotice(4, "Exercices interactifs (choix multiples, phrases à compléter, à remettre en ordre, à corriger) avec explications en français et adaptation à vos erreurs.") }
                items(topics, key = { it.topic }) { t ->
                    ListItem(headlineContent = { Text(t.topic) }, supportingContent = { Text("${t.exerciseCount} exercices dans la bibliothèque") })
                }
            }
        }
    }
}
