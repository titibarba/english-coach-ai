package com.englishcoachai.feature.vocabulary

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.VocabularyRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.EmptyState
import com.englishcoachai.core.designsystem.VocabularyCard
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.model.VocabularyCategory
import com.englishcoachai.core.model.VocabularyItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object VocabularyRoute

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VocabularyViewModel @Inject constructor(repo: VocabularyRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val category = MutableStateFlow<VocabularyCategory?>(null)
    val items: StateFlow<List<VocabularyItem>> = combine(query, category) { q, c -> q to c }
        .flatMapLatest { (q, c) -> repo.observe(c, q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val due = repo.observeOverdueCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}

fun NavGraphBuilder.vocabularyScreens(onBack: () -> Unit, openReview: (VocabularyCategory?) -> Unit) {
    composable<VocabularyRoute> {
        val vm: VocabularyViewModel = hiltViewModel()
        val items by vm.items.collectAsStateWithLifecycle()
        val query by vm.query.collectAsStateWithLifecycle()
        val category by vm.category.collectAsStateWithLifecycle()
        val speaker = rememberSpeaker()
        EcScreen("Vocabulaire", onBack = onBack) { pad ->
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Button(onClick = { openReview(category) }, modifier = Modifier.fillMaxWidth()) { Text("Réviser maintenant") }
                }
                item {
                    OutlinedTextField(query, { vm.query.value = it }, Modifier.fillMaxWidth().testTag("vocab_search"),
                        placeholder = { Text("Rechercher un mot ou une traduction") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true)
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(category == null, { vm.category.value = null }, { Text("Tous") })
                        VocabularyCategory.entries.filter { it != VocabularyCategory.CUSTOM }.forEach { c ->
                            FilterChip(category == c, { vm.category.value = c }, { Text(c.labelFr) })
                        }
                    }
                }
                if (items.isEmpty()) item { EmptyState(Icons.Outlined.SearchOff, "Aucun mot ne correspond.") }
                items(items, key = { it.id }) { VocabularyCard(it, speaker) }
            }
        }
    }
    reviewScreen(onBack)
}
