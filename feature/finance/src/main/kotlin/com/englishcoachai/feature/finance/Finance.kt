package com.englishcoachai.feature.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.VocabularyRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.designsystem.VocabularyCard
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.model.VocabularyCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object FinanceRoute

@HiltViewModel
class FinanceViewModel @Inject constructor(repo: VocabularyRepository) : ViewModel() {
    val terms = repo.observe(VocabularyCategory.FINANCE).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

fun NavGraphBuilder.financeScreen(onBack: () -> Unit, openReview: () -> Unit, openSimulations: () -> Unit) {
    composable<FinanceRoute> {
        val vm: FinanceViewModel = hiltViewModel()
        val terms by vm.terms.collectAsStateWithLifecycle()
        val speaker = rememberSpeaker()
        EcScreen("Finance et hypothèques", onBack = onBack) { pad ->
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Le vocabulaire du financement hypothécaire au Canada, avec les équivalents utilisés au Québec.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item { NavCard("Réviser la liste Finance and Mortgage", "${terms.size} termes · répétition espacée", Icons.Outlined.Style, openReview) }
                item { NavCard("Mettre en pratique", "Simulations : première rencontre, renouvellement, taux, qualification", Icons.Outlined.Work, openSimulations) }
                item { SectionTitle("Lexique") }
                items(terms, key = { it.id }) { VocabularyCard(it, speaker) }
            }
        }
    }
}
