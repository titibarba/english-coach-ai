package com.englishcoachai.core.designsystem

import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishcoachai.core.model.VocabularyItem
import java.util.Locale

/** Synthèse vocale de l'appareil en anglais nord-américain (fonctionne hors ligne si la voix est installée). */
class Speaker internal constructor(private val tts: TextToSpeech?, private val ready: () -> Boolean) {
    val isAvailable: Boolean get() = ready()
    fun speak(text: String, rate: Float = 0.9f) {
        tts?.setSpeechRate(rate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text.hashCode().toString())
    }
}

@Composable
fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val tts = remember {
        runCatching {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val r = engine?.setLanguage(Locale.CANADA) ?: TextToSpeech.LANG_NOT_SUPPORTED
                    val ok = r >= TextToSpeech.LANG_AVAILABLE || (engine?.setLanguage(Locale.US) ?: -2) >= TextToSpeech.LANG_AVAILABLE
                    ready = ok
                }
            }
            engine
        }.getOrNull()
    }
    DisposableEffect(tts) { onDispose { tts?.shutdown() } }
    return remember(tts) { Speaker(tts) { ready } }
}

@Composable
fun VocabularyCard(item: VocabularyItem, speaker: Speaker?, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    Card(
        onClick = { expanded = !expanded }, modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.term, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(item.ipa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LevelBadge(item.level)
                if (speaker != null) IconButton(onClick = { speaker.speak(item.term) }) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Écouter ${item.term}")
                }
            }
            Text(item.translationFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Text(item.definition, style = MaterialTheme.typography.bodyMedium)
                    Text("« ${item.example} »", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                    Text(if (item.isMastered) "Maîtrisé" else if (item.isLearned) "En apprentissage" else "Nouveau",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.isLearned) LinearProgressIndicator(
                        progress = { (item.intervalDays / 21f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
