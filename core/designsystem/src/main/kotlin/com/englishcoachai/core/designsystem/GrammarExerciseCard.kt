package com.englishcoachai.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.model.GrammarExerciseType
import kotlin.random.Random

/** Résultat d'une réponse, fourni par l'appelant (la vérification vit dans la logique pédagogique). */
data class ExerciseFeedback(val correct: Boolean, val userAnswer: String)

/**
 * Carte d'exercice interactive : choix multiple, phrase à corriger ou mots à remettre en ordre.
 * Le retour affiche la bonne réponse et l'explication en français.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrammarExerciseCard(
    exercise: GrammarExercise,
    feedback: ExerciseFeedback?,
    onSubmit: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row { Text("${exercise.topic} · ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary); LevelBadge(exercise.level) }
            val instruction = when (exercise.type) {
                GrammarExerciseType.CORRECT_SENTENCE -> "Corrigez la phrase :"
                GrammarExerciseType.REORDER -> "Remettez les mots dans l'ordre :"
                else -> "Choisissez la bonne réponse :"
            }
            Text(instruction, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(exercise.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("exercise_prompt"))
            when (exercise.type) {
                GrammarExerciseType.MULTIPLE_CHOICE, GrammarExerciseType.FILL_BLANK -> exercise.options.forEachIndexed { i, o ->
                    OutlinedButton(onClick = { onSubmit(o) }, enabled = feedback == null, modifier = Modifier.fillMaxWidth().testTag("choice_$i")) { Text(o) }
                }
                GrammarExerciseType.CORRECT_SENTENCE -> {
                    var text by rememberSaveable(exercise.id) { mutableStateOf(exercise.prompt) }
                    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().testTag("exercise_input"), enabled = feedback == null)
                    if (feedback == null) Button(onClick = { onSubmit(text) }, modifier = Modifier.testTag("exercise_check")) { Text("Vérifier") }
                }
                GrammarExerciseType.REORDER -> {
                    var picked by rememberSaveable(exercise.id) { mutableStateOf(listOf<Int>()) }
                    val order = rememberSaveable(exercise.id) { exercise.options.indices.shuffled(Random(exercise.id)) }
                    Text(picked.joinToString(" ") { exercise.options[it] }.ifEmpty { "…" }, style = MaterialTheme.typography.bodyLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        order.filter { it !in picked }.forEach { i ->
                            InputChip(selected = false, onClick = { if (feedback == null) picked = picked + i }, label = { Text(exercise.options[i]) },
                                modifier = Modifier.testTag("reorder_chip"))
                        }
                    }
                    if (feedback == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { picked = emptyList() }) { Text("Effacer") }
                        Button(onClick = { onSubmit(picked.joinToString(" ") { exercise.options[it] }) }, enabled = picked.size == exercise.options.size,
                            modifier = Modifier.testTag("exercise_check")) { Text("Vérifier") }
                    }
                }
            }
            if (feedback != null) {
                Card(colors = CardDefaults.cardColors(
                    containerColor = if (feedback.correct) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                )) {
                    Column(Modifier.padding(12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (feedback.correct) "Correct !" else "Pas tout à fait", fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("exercise_feedback"))
                        if (!feedback.correct) Text("Réponse attendue : ${exercise.answer.split('|').first()}", style = MaterialTheme.typography.bodyMedium)
                        Text(exercise.explanationFr, style = MaterialTheme.typography.bodySmall)
                    }
                }
                AssistChip(onClick = onNext, label = { Text("Suivant") }, modifier = Modifier.testTag("exercise_next"))
            }
        }
    }
}
