package com.englishcoachai.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.model.ThemeMode
import kotlinx.serialization.Serializable

@Serializable data object SettingsRoute

fun NavGraphBuilder.settingsScreen(onBack: () -> Unit) {
    composable<SettingsRoute> { SettingsScreen(hiltViewModel(), onBack) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    var name by rememberSaveable(profile?.id) { mutableStateOf(profile?.displayName.orEmpty()) }
    var occupation by rememberSaveable(profile?.id) { mutableStateOf(profile?.occupation.orEmpty()) }
    var goal by rememberSaveable(profile?.id) { mutableStateOf(profile?.dailyGoalMinutes ?: 30) }
    var days by rememberSaveable(profile?.id) { mutableStateOf(profile?.daysPerWeek ?: 5) }
    var backend by rememberSaveable(prefs.backendUrl) { mutableStateOf(prefs.backendUrl) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setReminder(granted, prefs.reminderHour, prefs.reminderMinute)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(context.contentResolver, uri)
    }

    EcScreen("Profil et paramètres", onBack = onBack, snackbarHostState = snackbar) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Profil")
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Prénom") }, singleLine = true)
            OutlinedTextField(occupation, { occupation = it }, Modifier.fillMaxWidth(), label = { Text("Poste") }, singleLine = true,
                placeholder = { Text("Ex. : conseiller en financement hypothécaire") })
            Text("Objectif quotidien : $goal min · $days jours par semaine", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(15, 30, 45, 60).forEach { FilterChip(goal == it, { goal = it }, { Text(if (it == 60) "1 h" else "$it min", maxLines = 1) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(3, 4, 5, 6, 7).forEach { FilterChip(days == it, { days = it }, { Text("$it j") }) } }
            Button(onClick = { vm.saveProfile(name, occupation, goal, days) }) { Text("Enregistrer le profil") }

            HorizontalDivider()
            SectionTitle("Apparence")
            ThemeMode.entries.forEach { m ->
                Row(Modifier.fillMaxWidth().selectable(prefs.themeMode == m, role = Role.RadioButton) { vm.setTheme(m) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(prefs.themeMode == m, null); Text(m.labelFr, Modifier.padding(start = 8.dp))
                }
            }

            HorizontalDivider()
            SectionTitle("Séances et rappels")
            Text("Durée par défaut d'une séance", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(10, 15, 30, 45).forEach { FilterChip(prefs.sessionMinutes == it, { vm.setSessionMinutes(it) }, { Text("$it min") }) } }
            ToggleRow("Rappel quotidien", "Chaque jour à %02d h %02d · bouton « Plus tard » pour déplacer la séance".format(prefs.reminderHour, prefs.reminderMinute), prefs.reminderEnabled) { on ->
                if (on && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else vm.setReminder(on, prefs.reminderHour, prefs.reminderMinute)
            }
            OutlinedButton(onClick = { showTime = true }) { Text("Changer l'heure du rappel") }

            HorizontalDivider()
            SectionTitle("Professeur IA")
            OutlinedTextField(backend, { backend = it }, Modifier.fillMaxWidth(), label = { Text("Adresse du serveur sécurisé (https://)") }, singleLine = true)
            Button(onClick = { vm.setBackendUrl(backend) }) { Text("Enregistrer l'adresse") }
            val hasCode by vm.hasAccessCode.collectAsStateWithLifecycle()
            var code by rememberSaveable { mutableStateOf("") }
            OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth().testTag("access_code"), singleLine = true,
                label = { Text(if (hasCode) "Code d'accès (enregistré — saisir pour remplacer)" else "Code d'accès au serveur") },
                visualTransformation = PasswordVisualTransformation())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.saveAccessCode(code); code = "" }, enabled = code.isNotBlank()) { Text("Enregistrer le code") }
                if (hasCode) OutlinedButton(onClick = { vm.saveAccessCode("") }) { Text("Supprimer") }
            }
            OutlinedButton(onClick = vm::testConnection, modifier = Modifier.fillMaxWidth()) { Text("Tester la connexion") }
            Text("Aucune clé d'API n'est stockée dans l'application : le serveur détient les secrets. Sans serveur, le professeur fonctionne en mode hors ligne.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(vm.usageSummary, style = MaterialTheme.typography.bodySmall)

            HorizontalDivider()
            SectionTitle("Confidentialité et consentements")
            ToggleRow("Professeur IA en ligne", "Envoie vos messages et un contexte pédagogique minimal (mode, niveau, erreurs fréquentes) au serveur. Ni nom ni courriel.", prefs.cloudAiConsent, vm::setCloudConsent)
            ToggleRow("Enregistrement vocal", "Autorise l'enregistrement de votre voix pour la prononciation et la conversation vocale. Les fichiers restent sur l'appareil.", prefs.voiceRecordingConsent, vm::setVoiceConsent)
            ToggleRow("Amélioration des modèles", "Autorise l'utilisation de vos échanges pour entraîner des modèles. Désactivé par défaut ; jamais activé sans votre accord.", prefs.modelTrainingConsent, vm::setTrainingConsent)
            Text("Vos données sont chiffrées sur l'appareil (base SQLCipher, clé protégée par l'Android Keystore) et transmises uniquement en HTTPS.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { exportLauncher.launch("english-coach-export.json") }, Modifier.fillMaxWidth()) { Text("Exporter mes données") }
            OutlinedButton(onClick = { confirm = "conversations" }, Modifier.fillMaxWidth()) { Text("Supprimer toutes les conversations") }
            OutlinedButton(onClick = { confirm = "audio" }, Modifier.fillMaxWidth()) { Text("Supprimer tous les enregistrements audio") }
        }
    }

    if (showTime) {
        val state = rememberTimePickerState(prefs.reminderHour, prefs.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("Heure du rappel") },
            text = { TimePicker(state) },
            confirmButton = { TextButton(onClick = { vm.setReminder(true, state.hour, state.minute); showTime = false }) { Text("Valider") } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Annuler") } },
        )
    }
    confirm?.let { what ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (what == "audio") "Supprimer les enregistrements ?" else "Supprimer les conversations ?") },
            text = { Text("Cette action est définitive.") },
            confirmButton = { TextButton(onClick = { if (what == "audio") vm.deleteAudio() else vm.deleteConversations(); confirm = null }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}
