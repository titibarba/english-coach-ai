package com.englishcoachai.feature.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.PhaseNotice
import com.englishcoachai.core.designsystem.SectionTitle
import kotlinx.serialization.Serializable

@Serializable data object ListeningRoute

fun NavGraphBuilder.listeningScreen(onBack: () -> Unit, openListeningTutor: () -> Unit) {
    composable<ListeningRoute> { ListeningScreen(onBack, openListeningTutor) }
}

@Composable
fun ListeningScreen(onBack: () -> Unit, openListeningTutor: () -> Unit) {
    EcScreen("Compréhension orale", onBack = onBack) { pad ->
        Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PhaseNotice(7, "Bibliothèque de dialogues originaux (lents, normaux, rapides ; accents canadien, américain, britannique ; " +
                "contextes professionnels et financiers), questions après chaque écoute, réécoute et progression automatique.")
            SectionTitle("Disponible maintenant")
            NavCard("Écoute active avec le professeur", "Le professeur vous lit une phrase et vous pose une question", Icons.Outlined.Headphones, openListeningTutor)
            Text("Astuce : en conversation, demandez « Could you say that again, more slowly? »", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
