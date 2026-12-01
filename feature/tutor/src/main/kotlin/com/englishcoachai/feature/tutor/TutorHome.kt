package com.englishcoachai.feature.tutor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.House
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.designsystem.SectionTitle
import com.englishcoachai.core.model.TutorMode

internal fun TutorMode.icon() = when (this) {
    TutorMode.FREE -> Icons.Outlined.Chat
    TutorMode.EVERYDAY -> Icons.Outlined.Coffee
    TutorMode.PROFESSIONAL -> Icons.Outlined.Work
    TutorMode.MORTGAGE_CLIENT -> Icons.Outlined.House
    TutorMode.MEETING -> Icons.Outlined.Groups
    TutorMode.FINANCE_DISCUSSION -> Icons.Outlined.AccountBalance
    TutorMode.LISTENING -> Icons.Outlined.Headphones
}

@Composable
fun TutorHomeScreen(onMode: (TutorMode) -> Unit, onVoice: () -> Unit) {
    EcScreen("Professeur IA") { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Votre professeur parle principalement anglais, pose une question à la fois et regroupe les corrections pour ne pas interrompre la conversation.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { NavCard("Conversation vocale", "Parler et écouter le professeur", Icons.Outlined.Mic, onVoice) }
            item { SectionTitle("Modes de conversation écrite") }
            items(TutorMode.entries, key = { it.name }) { m -> NavCard(m.labelFr, m.description, m.icon(), { onMode(m) }) }
        }
    }
}
