package com.englishcoachai.feature.pronunciation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.PronunciationRepository
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.model.VoiceStats
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationBank
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object PronunciationRoute

@HiltViewModel
class PronunciationViewModel @Inject constructor(repo: PronunciationRepository) : ViewModel() {
    val stats = repo.stats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

fun NavGraphBuilder.pronunciationScreens(onBack: () -> Unit, openDrill: (String) -> Unit) {
    composable<PronunciationRoute> {
        val vm: PronunciationViewModel = hiltViewModel()
        val stats by vm.stats.collectAsStateWithLifecycle()
        PronunciationScreen(stats, onBack, openDrill)
    }
    drillScreen(onBack)
}

@Composable
fun PronunciationScreen(stats: VoiceStats?, onBack: () -> Unit, openDrill: (String) -> Unit) {
    EcScreen("Prononciation", onBack = onBack) { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { VoiceStatsCard(stats) }
            item { SectionTitle("Sons difficiles pour les francophones") }
            items(PronunciationBank.drills, key = { it.code }) { d ->
                NavCard("${d.title}  ${d.ipa}", d.tip, Icons.Outlined.RecordVoiceOver, { openDrill(d.code) })
            }
        }
    }
}

@Composable
fun VoiceStatsCard(stats: VoiceStats?) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Vos indicateurs vocaux", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (stats == null || stats.attempts == 0) {
                Text("Choisissez un son, écoutez le modèle, puis lisez la phrase à voix haute.", style = MaterialTheme.typography.bodySmall)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Metric("Intelligibilité", stats.averageMatch?.let { "${(it * 100).toInt()} %" } ?: "—")
                    Metric("Débit", stats.averageWordsPerMinute?.let { "${it.toInt()} mots/min" } ?: "—")
                    Metric("Pauses", stats.averagePauses?.let { "%.1f".format(it) } ?: "—")
                }
                if (stats.wordsToWork.isNotEmpty()) Text("Mots à retravailler : " + stats.wordsToWork.joinToString(", "), style = MaterialTheme.typography.bodySmall)
            }
            Text("Intelligibilité = mots reconnus par la reconnaissance vocale. Ce n'est pas une mesure de l'accent.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
