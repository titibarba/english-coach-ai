package com.englishcoachai.feature.simulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.ContentRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.model.ProfessionalScenario
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object SimulationRoute

@HiltViewModel
class SimulationViewModel @Inject constructor(content: ContentRepository) : ViewModel() {
    val scenarios = content.scenarios.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

fun NavGraphBuilder.simulationScreen(onBack: () -> Unit, start: (ProfessionalScenario) -> Unit) {
    composable<SimulationRoute> {
        val vm: SimulationViewModel = hiltViewModel()
        val scenarios by vm.scenarios.collectAsStateWithLifecycle()
        EcScreen("Simulations professionnelles", onBack = onBack) { pad ->
            LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("Le professeur IA joue le client ou les participants. Touchez « Évaluer » en fin de simulation : fluidité, vocabulaire, " +
                        "grammaire, compréhension, professionnalisme et clarté. Sans serveur IA, l'interlocuteur suit un script hors ligne.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    Text("${scenarios.size} scénarios, du premier contact client au comité de crédit.", style = MaterialTheme.typography.labelMedium)
                }
                itemsIndexed(scenarios, key = { _, s -> s.id }) { i, s ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Scénario ${i + 1} · ${s.title}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                LevelBadge(s.minLevel)
                            }
                            Text(s.description, style = MaterialTheme.typography.bodyMedium)
                            Text("Votre objectif : ${s.userGoal}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { start(s) }) { Text("Commencer") }
                        }
                    }
                }
            }
        }
    }
}
