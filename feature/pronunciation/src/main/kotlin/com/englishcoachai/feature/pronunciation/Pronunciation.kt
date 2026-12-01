package com.englishcoachai.feature.pronunciation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.designsystem.Speaker
import com.englishcoachai.core.designsystem.rememberSpeaker
import kotlinx.serialization.Serializable

@Serializable data object PronunciationRoute

data class SoundDrill(val title: String, val ipa: String, val tip: String, val words: List<String>, val sentence: String)

/** Sons et traits prosodiques difficiles pour les francophones. */
val FRANCOPHONE_DRILLS = listOf(
    SoundDrill("« th » sourd", "/θ/", "Bout de la langue entre les dents, soufflez sans faire vibrer la voix. Ce n'est ni « s » ni « f ».",
        listOf("think", "three", "thank you", "monthly"), "I think the third payment is due this month."),
    SoundDrill("« th » sonore", "/ð/", "Même position que /θ/, mais la voix vibre. Ce n'est pas « d » ni « z ».",
        listOf("this", "the", "other", "whether"), "The other option is better for them."),
    SoundDrill("« h » aspiré", "/h/", "Expirez un petit souffle, comme pour embuer une vitre. Ne l'omettez pas, et ne l'ajoutez pas devant les voyelles.",
        listOf("home", "house", "how", "higher"), "How high is the home equity on your house?"),
    SoundDrill("Voyelle brève /ɪ/ et longue /iː/", "/ɪ/ · /iː/", "/ɪ/ est court et détendu (live, ship) ; /iː/ est long et tendu (leave, sheep). La différence change le sens.",
        listOf("live / leave", "fill / feel", "ship / sheep", "bit / beat"), "Please fill in the form if you feel ready."),
    SoundDrill("/æ/ et /ɛ/", "/æ/ · /ɛ/", "/æ/ s'ouvre davantage, la mâchoire descend (bad, rate en anglais canadien reste /eɪ/). /ɛ/ est plus fermé (bed).",
        listOf("bad / bed", "man / men", "balance", "tax"), "The bank balance and the tax amount are on the last page."),
    SoundDrill("Terminaison « -ed »", "/t/ · /d/ · /ɪd/", "Après un son sourd : /t/ (worked). Après un son voisé : /d/ (called). Après t ou d : /ɪd/ (wanted). Le « e » ne se prononce généralement pas.",
        listOf("worked", "called", "approved", "wanted", "needed"), "We reviewed and approved the file you submitted."),
    SoundDrill("Le « r » anglais", "/ɹ/", "La langue ne touche rien et recule légèrement ; les lèvres s'arrondissent un peu. Aucun frottement dans la gorge.",
        listOf("rate", "renewal", "credit", "refinancing"), "Your renewal rate is really competitive."),
    SoundDrill("Accent tonique des mots", "ˈ", "En anglais, une syllabe est nettement plus forte. Mortgage : MOR-gage (le t est muet). Le nom REcord, le verbe reCORD.",
        listOf("MORTgage", "deVELopment", "eCOnomy", "aMORtization"), "The mortgage development team will present the economy update."),
    SoundDrill("Rythme et intonation", "↗ ↘", "Les mots importants sont accentués, les petits mots sont réduits (to → /tə/). Les questions fermées montent ↗, les questions ouvertes descendent ↘.",
        listOf("Do you want to renew? ↗", "When does your term end? ↘"), "I'd like to talk to you about your options."),
)

fun NavGraphBuilder.pronunciationScreen(onBack: () -> Unit) {
    composable<PronunciationRoute> { PronunciationScreen(onBack) }
}

@Composable
fun PronunciationScreen(onBack: () -> Unit) {
    val speaker = rememberSpeaker()
    EcScreen("Prononciation", onBack = onBack) { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                PhaseNotice(6, "Enregistrement de votre voix, réécoute, transcription et comparaison mot à mot avec la phrase cible. " +
                    "L'application distinguera la qualité de transcription, la fluidité et la prononciation, sans prétendre mesurer un phonème que le moteur ne fournit pas.")
            }
            item { Text("Écoutez le modèle (voix de l'appareil) et répétez à voix haute.", style = MaterialTheme.typography.bodyMedium) }
            items(FRANCOPHONE_DRILLS, key = { it.title }) { DrillCard(it, speaker) }
        }
    }
}

@Composable
private fun DrillCard(d: SoundDrill, speaker: Speaker) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row { Text("${d.title}  ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold); Text(d.ipa, color = MaterialTheme.colorScheme.secondary) }
            Text(d.tip, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                d.words.take(3).forEach { w -> AssistChip(onClick = { speaker.speak(w.replace(Regex("[↗↘]"), ""), 0.8f) }, label = { Text(w) }) }
            }
            AssistChip(
                onClick = { speaker.speak(d.sentence, 0.85f) }, label = { Text(d.sentence) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Écouter") },
            )
        }
    }
}
