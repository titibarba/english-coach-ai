package com.englishcoachai.feature.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.pedagogy.ProgramBlueprint
import com.englishcoachai.core.pedagogy.WeekPlan
import kotlinx.serialization.Serializable

@Serializable data object ProgramRoute

fun NavGraphBuilder.programScreen() {
    composable<ProgramRoute> { ProgramScreen(ProgramBlueprint.weeks) }
}

@Composable
fun ProgramScreen(weeks: List<WeekPlan>) {
    EcScreen("Mon programme") { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Programme initial de ${ProgramBlueprint.INITIAL_WEEKS} semaines · 30 min/jour · 5 jours/semaine",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                PhaseNotice(3, "Ce parcours de référence sera personnalisé selon votre test de positionnement (phase 2) " +
                    "et vos erreurs récurrentes, avec génération des leçons quotidiennes (phase 3).")
            }
            item { ModuleLegend() }
            items(weeks, key = { it.week }) { WeekCard(it) }
        }
    }
}

@Composable
private fun ModuleLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LearningModule.entries.forEachIndexed { i, m ->
            Text("Module ${i + 1} · ${m.labelFr} — ${m.description}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WeekCard(w: WeekPlan) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Text("S${w.week}", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(w.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(w.primaryModule.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text(w.topics.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                Text("Grammaire : ${w.grammarFocus}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
