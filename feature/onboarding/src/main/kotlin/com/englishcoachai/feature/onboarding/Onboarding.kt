package com.englishcoachai.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.designsystem.MaxContentWidth
import com.englishcoachai.core.model.DEFAULT_LEARNING_GOALS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object OnboardingRoute

@Serializable
data class OnboardingState(
    val step: Int = 0,
    val name: String = "",
    val occupation: String = "",
    val goalMinutes: Int = 30,
    val daysPerWeek: Int = 5,
    val goals: List<String> = DEFAULT_LEARNING_GOALS,
    val voiceConsent: Boolean = false,
    val cloudConsent: Boolean = false,
    val saving: Boolean = false,
) {
    val canContinue: Boolean get() = when (step) {
        1 -> name.isNotBlank()
        2 -> goals.isNotEmpty()
        else -> true
    }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val users: UserRepository,
    private val prefs: PreferencesRepository,
) : ViewModel() {
    // État conservé (JSON) en cas d'arrêt du processus : rotation, mise en arrière-plan.
    private val _state = MutableStateFlow(
        saved.get<String>(KEY)?.let { runCatching { Json.decodeFromString(OnboardingState.serializer(), it) }.getOrNull() } ?: OnboardingState()
    )
    val state: StateFlow<OnboardingState> = _state
    private fun update(f: (OnboardingState) -> OnboardingState) {
        _state.value = f(_state.value)
        saved[KEY] = Json.encodeToString(OnboardingState.serializer(), _state.value)
    }

    fun next() = update { if (it.canContinue) it.copy(step = (it.step + 1).coerceAtMost(LAST_STEP)) else it }
    fun back() = update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }
    fun setName(v: String) = update { it.copy(name = v.take(40)) }
    fun setOccupation(v: String) = update { it.copy(occupation = v.take(60)) }
    fun setGoalMinutes(v: Int) = update { it.copy(goalMinutes = v) }
    fun setDays(v: Int) = update { it.copy(daysPerWeek = v) }
    fun toggleGoal(g: String) = update { it.copy(goals = if (g in it.goals) it.goals - g else it.goals + g) }
    fun setVoice(v: Boolean) = update { it.copy(voiceConsent = v) }
    fun setCloud(v: Boolean) = update { it.copy(cloudConsent = v) }

    fun finish(then: () -> Unit) {
        val s = state.value
        if (s.saving) return
        update { it.copy(saving = true) }
        viewModelScope.launch {
            prefs.setVoiceRecordingConsent(s.voiceConsent)
            prefs.setCloudAiConsent(s.cloudConsent)
            prefs.setSessionMinutes(s.goalMinutes.coerceAtMost(45))
            users.completeOnboarding(s.name, s.occupation, s.goalMinutes, s.daysPerWeek, s.goals)
            then()
        }
    }

    companion object {
        const val LAST_STEP = 4
        private const val KEY = "onboarding"
    }
}

fun NavGraphBuilder.onboardingScreen(onStartTest: () -> Unit, onSkipTest: () -> Unit) {
    composable<OnboardingRoute> {
        val vm: OnboardingViewModel = hiltViewModel()
        val s by vm.state.collectAsStateWithLifecycle()
        OnboardingScreen(s, vm, onStartTest = { vm.finish(onStartTest) }, onSkipTest = { vm.finish(onSkipTest) })
    }
}

@Composable
fun OnboardingScreen(s: OnboardingState, vm: OnboardingViewModel, onStartTest: () -> Unit, onSkipTest: () -> Unit) {
    Scaffold { pad ->
        Column(Modifier.fillMaxSize().padding(pad), horizontalAlignment = Alignment.CenterHorizontally) {
            LinearProgressIndicator(progress = { (s.step + 1) / (OnboardingViewModel.LAST_STEP + 1f) }, modifier = Modifier.fillMaxWidth())
            Column(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AnimatedContent(s.step, label = "step") { step ->
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        when (step) {
                            0 -> Welcome()
                            1 -> ProfileStep(s, vm)
                            2 -> GoalsStep(s, vm)
                            3 -> PrivacyStep(s, vm)
                            else -> TestIntro()
                        }
                    }
                }
            }
            Row(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.step > 0) TextButton(onClick = vm::back) { Text("Retour") }
                Spacer(Modifier.weight(1f))
                if (s.step < OnboardingViewModel.LAST_STEP) {
                    Button(onClick = vm::next, enabled = s.canContinue, modifier = Modifier.testTag("onboarding_next")) {
                        Text(if (s.step == 0) "Commencer" else "Continuer")
                    }
                } else {
                    OutlinedButton(onClick = onSkipTest, enabled = !s.saving) { Text("Plus tard") }
                    Spacer(Modifier.padding(4.dp))
                    Button(onClick = onStartTest, enabled = !s.saving) { Text("Passer le test") }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Welcome() {
    Title("Bienvenue dans English Coach AI")
    Body("Votre professeur d'anglais personnel, pensé pour le financement hypothécaire au Canada.")
    Body("• Un parcours initial de 12 semaines, 30 minutes par jour, 5 jours par semaine\n" +
        "• Des conversations, des simulations de clients et le vocabulaire financier canadien\n" +
        "• Un programme qui s'adapte à votre niveau réel, mesuré honnêtement")
    Body("L'interface est en français ; l'apprentissage se fait principalement en anglais.")
}

@Composable
private fun ProfileStep(s: OnboardingState, vm: OnboardingViewModel) {
    Title("Votre profil")
    OutlinedTextField(s.name, vm::setName, Modifier.fillMaxWidth().testTag("onboarding_name"), label = { Text("Prénom") }, singleLine = true)
    OutlinedTextField(s.occupation, vm::setOccupation, Modifier.fillMaxWidth(), label = { Text("Poste (facultatif)") }, singleLine = true,
        placeholder = { Text("Ex. : conseiller en financement hypothécaire") })
    Text("Temps par jour", style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(15, 30, 45, 60).forEach { FilterChip(s.goalMinutes == it, { vm.setGoalMinutes(it) }, { Text(if (it == 60) "1 h" else "$it min", maxLines = 1) }) } }
    Text("Jours par semaine", style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(3, 4, 5, 6, 7).forEach { FilterChip(s.daysPerWeek == it, { vm.setDays(it) }, { Text("$it") }) } }
    Body("Recommandé : 30 minutes, 5 jours par semaine. Vous pourrez changer ces réglages à tout moment.")
}

@Composable
private fun GoalsStep(s: OnboardingState, vm: OnboardingViewModel) {
    Title("Vos objectifs")
    Body("Ils orientent le programme et les mises en situation.")
    DEFAULT_LEARNING_GOALS.forEach { g ->
        Row(
            Modifier.fillMaxWidth().toggleable(g in s.goals, role = Role.Checkbox) { vm.toggleGoal(g) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Checkbox(g in s.goals, null); Text(g, Modifier.padding(start = 12.dp)) }
    }
}

@Composable
private fun PrivacyStep(s: OnboardingState, vm: OnboardingViewModel) {
    Title("Vos données")
    Body("Votre progression reste sur votre téléphone, dans une base chiffrée. Rien n'est envoyé sans votre accord, " +
        "et vous pouvez exporter ou supprimer vos données à tout moment dans les paramètres.")
    ConsentRow("Professeur IA en ligne", "Envoie vos messages et un contexte pédagogique minimal (jamais votre nom) au serveur IA.", s.cloudConsent, vm::setCloud)
    ConsentRow("Enregistrement vocal", "Permet d'enregistrer votre voix pour la prononciation. Les fichiers restent sur l'appareil.", s.voiceConsent, vm::setVoice)
    Body("Vos échanges ne servent jamais à entraîner des modèles sans un consentement distinct et explicite.")
}

@Composable
private fun ConsentRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun TestIntro() {
    Title("Test de positionnement")
    Body("Environ 20 à 30 minutes. Il mesure séparément 8 compétences pour bâtir votre programme.")
    Body("• Mesurées par questions : vocabulaire, grammaire, compréhension écrite, compréhension orale (avec le son)\n" +
        "• Expression écrite : un court courriel, plus une auto-évaluation\n" +
        "• Expression orale, prononciation, fluidité : auto-évaluation pour l'instant ; elles seront mesurées à la voix plus tard")
    Body("Le test s'arrête dès qu'un niveau devient trop difficile : c'est normal. Répondez sans dictionnaire ; " +
        "un résultat honnête donne un meilleur programme.")
}
