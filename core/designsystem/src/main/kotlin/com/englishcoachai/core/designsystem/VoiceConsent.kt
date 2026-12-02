package com.englishcoachai.core.designsystem

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Consentement explicite avant tout enregistrement de la voix (Loi 25). */
@Composable
fun VoiceConsentDialog(onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enregistrement de votre voix") },
        text = {
            Text(
                "Pour analyser votre prononciation, l'application enregistre votre voix et la fait transcrire par le service " +
                    "de reconnaissance vocale d'Android (sur l'appareil lorsque c'est possible).\n\n" +
                    "• Les enregistrements restent sur votre téléphone, pour la réécoute.\n" +
                    "• Ils ne sont jamais envoyés au professeur IA ni utilisés pour entraîner des modèles.\n" +
                    "• Vous pouvez les supprimer à tout moment dans Paramètres."
            )
        },
        confirmButton = { TextButton(onClick = onAccept) { Text("J'accepte") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Pas maintenant") } },
    )
}
