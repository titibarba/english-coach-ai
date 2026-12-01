package com.englishcoachai.feature.assessment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishcoachai.core.designsystem.LevelBadge
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.evaluation.PlacementResult
import com.englishcoachai.core.evaluation.SkillResult
import com.englishcoachai.core.model.AssessmentMethod

@Composable
fun ResultContent(r: PlacementResult, onOpenProgram: () -> Unit, onExit: () -> Unit) {
    Text("Votre profil par compétence", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Niveau de travail  ", style = MaterialTheme.typography.titleSmall)
                LevelBadge(r.workingLevel)
            }
            Text("Utilisé pour adapter les cours et le professeur. C'est la médiane de vos compétences mesurées par test, et non un niveau officiel.",
                style = MaterialTheme.typography.bodySmall)
            Text(r.globalLevelReasonFr, style = MaterialTheme.typography.bodySmall)
        }
    }
    SectionTitle("Détail")
    r.skills.forEach { SkillRow(it) }
    if (r.skills.any { it.capped }) {
        Text("* Auto-évaluation ramenée à votre meilleur niveau de compréhension mesuré : on s'exprime rarement mieux qu'on ne comprend.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionTitle("Vos priorités")
    r.focusSkills.forEachIndexed { i, s -> Text("${i + 1}. ${s.labelFr}", style = MaterialTheme.typography.bodyLarge) }
    if (r.weakGrammarTopics.isNotEmpty()) Text("Grammaire à revoir : ${r.weakGrammarTopics.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
    Text("Votre programme de 12 semaines a été mis à jour en conséquence. Refaites ce test dans environ 4 semaines pour mesurer vos progrès.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(onClick = onOpenProgram, modifier = Modifier.fillMaxWidth()) { Text("Voir mon programme") }
    OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Terminer") }
}

@Composable
private fun SkillRow(r: SkillResult) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.skill.labelFr + if (r.capped) " *" else "", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            LevelBadge(r.level)
        }
        if (r.level != null) LinearProgressIndicator(progress = { r.score / 100f }, modifier = Modifier.fillMaxWidth())
        Text(
            when {
                r.level == null -> "Non évalué"
                r.method == AssessmentMethod.TEST -> "${r.method.labelFr} · ${r.correct}/${r.answered} bonnes réponses" +
                    if (!r.levelReached) " · A1 pas encore acquis" else ""
                else -> r.method.labelFr + if (!r.levelReached) " · A1 pas encore acquis" else ""
            },
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
