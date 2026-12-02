package com.englishcoachai.feature.assessment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.Speaker
import com.englishcoachai.core.designsystem.rememberSpeaker
import com.englishcoachai.core.evaluation.MEASURED_LEVELS
import com.englishcoachai.core.evaluation.PlacementBank
import kotlinx.serialization.Serializable

@Serializable data object AssessmentRoute

const val MAX_PLAYS = 2
private const val VOICE_INIT_TIMEOUT_MS = 4_000L

fun NavGraphBuilder.assessmentScreen(onExit: () -> Unit, onOpenProgram: () -> Unit) {
    composable<AssessmentRoute> {
        val vm: AssessmentViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        val result by vm.result.collectAsStateWithLifecycle()
        val writingStatus by vm.writingStatus.collectAsStateWithLifecycle()
        var confirmExit by rememberSaveable { mutableStateOf(false) }
        val running = s.phase == Phase.RUNNING
        BackHandler(enabled = running) { confirmExit = true }
        EcScreen(
            title = "Test de positionnement",
            actions = { IconButton(onClick = { if (running) confirmExit = true else onExit() }) { Icon(Icons.Outlined.Close, "Quitter le test") } },
        ) { pad ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (s.phase) {
                    Phase.INTRO -> Intro(vm::start)
                    Phase.RUNNING -> Running(vm, s)
                    Phase.SAVING -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(); Text("  Calcul de votre profil…") }
                    Phase.RESULT -> result?.let {
                        writingStatus?.let { w -> Text(w, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("writing_ai_status")) }
                        ResultContent(it, onOpenProgram, onExit)
                    }
                }
            }
        }
        if (confirmExit) AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Quitter le test ?") },
            text = { Text("Vos réponses ne seront pas enregistrées. Vous pourrez refaire le test plus tard.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onExit() }) { Text("Quitter") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Continuer le test") } },
        )
    }
}

@Composable
private fun Intro(onStart: () -> Unit) {
    Text("Avant de commencer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    Text("• 9 sections, environ 20 à 30 minutes. Activez le son pour la compréhension orale.\n" +
        "• Chaque section devient plus difficile, puis s'arrête dès qu'un niveau n'est pas atteint.\n" +
        "• Répondez sans aide : si vous ne savez pas, choisissez la réponse qui vous semble la plus probable.\n" +
        "• Le niveau maximal mesuré par ce test est C1.", style = MaterialTheme.typography.bodyLarge)
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().testTag("assessment_start")) { Text("Commencer le test") }
}

@Composable
private fun Running(vm: AssessmentViewModel, s: RunState) {
    val section = vm.section
    LinearProgressIndicator(progress = { (s.section + s.level / MEASURED_LEVELS.size.toFloat()) / Section.entries.size }, modifier = Modifier.fillMaxWidth())
    Text("Section ${s.section + 1} / ${Section.entries.size} · ${section.titleFr}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    s.error?.let {
        Text(it, color = MaterialTheme.colorScheme.error)
        Button(onClick = vm::retrySave) { Text("Réessayer") }
    }
    when (section.kind) {
        SectionKind.OBJECTIVE -> ObjectiveQuestion(vm, s, section)
        SectionKind.WRITING_SAMPLE -> WritingSample(s.writing, vm::setWriting, vm::continueWriting)
        SectionKind.SELF -> SelfAssessment(vm, s)
    }
}

@Composable
private fun ObjectiveQuestion(vm: AssessmentViewModel, s: RunState, section: Section) {
    val speaker = rememberSpeaker()
    val item = vm.currentItem() ?: return
    val stimulus = item.stimulusId?.let(PlacementBank::stimulus)
    if (section == Section.LISTENING) {
        // La voix s'initialise de façon asynchrone : on patiente avant de conclure qu'elle est indisponible.
        var waited by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(VOICE_INIT_TIMEOUT_MS); waited = true }
        if (!speaker.isAvailable && !waited) {
            Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(); Text("  Préparation de la voix…") }
            return
        }
        if (!speaker.isAvailable) {
            Text("La synthèse vocale anglaise n'est pas disponible sur cet appareil (ou se prépare encore). " +
                "Installez une voix anglaise dans les paramètres Android pour être évalué en compréhension orale.",
                style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = vm::skipSection, modifier = Modifier.testTag("skip_section")) { Text("Passer (compétence non évaluée)") }
            return
        }
        val plays = s.plays[stimulus!!.id] ?: 0
        ListenCard(plays, speaker) { speaker.speak(stimulus.text, stimulus.speechRate); vm.recordPlay(stimulus.id) }
        if (plays == 0) return
    } else if (stimulus != null) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Text(stimulus.text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
    Text(item.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("question"))
    item.options.forEachIndexed { i, option ->
        OutlinedButton(onClick = { vm.answer(i) }, modifier = Modifier.fillMaxWidth().testTag("option_$i")) {
            Text(option, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ListenCard(plays: Int, speaker: Speaker, onPlay: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Écoutez l'extrait (2 écoutes maximum), puis répondez.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onPlay, enabled = plays < MAX_PLAYS && speaker.isAvailable) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, null)
                Text(if (plays == 0) "  Écouter" else "  Réécouter (${MAX_PLAYS - plays} restante)")
            }
        }
    }
}

@Composable
private fun WritingSample(text: String, onChange: (String) -> Unit, onContinue: () -> Unit) {
    val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    Text(PlacementBank.WRITING_PROMPT, style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(text, onChange, Modifier.fillMaxWidth().testTag("writing_input"), minLines = 6, placeholder = { Text("Dear …,") })
    Text("$words mot(s)", style = MaterialTheme.typography.labelMedium)
    Text("Ce texte est conservé sur l'appareil. Il sera noté par le professeur IA lorsque celui-ci sera connecté ; " +
        "en attendant, votre niveau d'expression écrite provient de l'auto-évaluation suivante.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().testTag("writing_continue")) { Text(if (words == 0) "Passer" else "Continuer") }
}

@Composable
private fun SelfAssessment(vm: AssessmentViewModel, s: RunState) {
    Text("Cochez seulement ce que vous pouvez faire aujourd'hui, sans aide.", style = MaterialTheme.typography.bodyMedium)
    vm.currentStatements(s).forEach { st ->
        Row(
            Modifier.fillMaxWidth().toggleable(st.id in s.pendingYes, role = Role.Checkbox) { vm.togglePending(st.id) }.padding(vertical = 6.dp).testTag("cando_${st.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) { Checkbox(st.id in s.pendingYes, null); Text(st.textFr, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge) }
    }
    Button(onClick = vm::confirmSelf, modifier = Modifier.fillMaxWidth().testTag("self_continue")) { Text("Continuer") }
}
