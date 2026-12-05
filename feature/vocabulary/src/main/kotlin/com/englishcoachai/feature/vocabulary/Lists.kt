package com.englishcoachai.feature.vocabulary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishcoachai.core.model.VocabularyItem
import com.englishcoachai.core.model.VocabularyList

@Composable
internal fun ListsTab(
    lists: List<VocabularyList>, pad: PaddingValues, openReview: (Long) -> Unit, delete: (Long) -> Unit,
    createList: (String) -> Unit, addWord: (String, String, String, String, Long?) -> Unit,
) {
    var confirmDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    // Formulaires intégrés à la page plutôt qu'en dialogue : plus confortables avec le clavier ouvert sur téléphone.
    var form by rememberSaveable { mutableStateOf(0) } // 0 = aucun, 1 = nouvelle liste, 2 = nouveau mot
    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { form = if (form == 1) 0 else 1 }, modifier = Modifier.testTag("new_list")) { Text("Nouvelle liste") }
                OutlinedButton(onClick = { form = if (form == 2) 0 else 2 }, modifier = Modifier.testTag("new_word")) { Text("Ajouter un mot") }
            }
        }
        if (form == 1) item { NewListForm(onCancel = { form = 0 }) { createList(it); form = 0 } }
        if (form == 2) item { NewWordForm(lists.filter { !it.isSystem }, onCancel = { form = 0 }) { t, tr, d, e, l -> addWord(t, tr, d, e, l); form = 0 } }
        item {
            Text("Ajoutez un mot du lexique avec l'icône de liste, ou vos propres expressions rencontrées au travail.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(lists, key = { it.id }) { l ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (!l.isSystem) IconButton(onClick = { confirmDelete = l.id }) { Icon(Icons.Outlined.Delete, "Supprimer la liste ${l.name}") }
                    }
                    Text("${l.items.size} mot(s)" + if (l.isSystem) " · liste fournie" else "", style = MaterialTheme.typography.bodySmall)
                    if (l.items.isNotEmpty()) Text(l.items.take(6).joinToString(" · ") { it.term } + if (l.items.size > 6) " …" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { openReview(l.id) }, enabled = l.items.isNotEmpty(), modifier = Modifier.testTag("review_list_${l.name}")) { Text("Réviser cette liste") }
                }
            }
        }
    }
    confirmDelete?.let { id ->
        AlertDialog(onDismissRequest = { confirmDelete = null }, title = { Text("Supprimer la liste ?") },
            text = { Text("Les mots restent dans votre lexique et gardent leur progression.") },
            confirmButton = { TextButton(onClick = { delete(id); confirmDelete = null }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Annuler") } })
    }
}

@Composable
private fun FormCard(content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
internal fun NewListForm(onCancel: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    FormCard {
        Text("Nouvelle liste", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth().testTag("list_name"), label = { Text("Nom") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onSave(name) }, enabled = name.isNotBlank(), modifier = Modifier.testTag("save_list")) { Text("Créer") }
            TextButton(onClick = onCancel) { Text("Annuler") }
        }
    }
}

@Composable
internal fun NewWordForm(lists: List<VocabularyList>, onCancel: () -> Unit, onSave: (String, String, String, String, Long?) -> Unit) {
    var term by rememberSaveable { mutableStateOf("") }
    var tr by rememberSaveable { mutableStateOf("") }
    var def by rememberSaveable { mutableStateOf("") }
    var ex by rememberSaveable { mutableStateOf("") }
    var listId by rememberSaveable { mutableStateOf<Long?>(lists.firstOrNull()?.id) }
    FormCard {
        Text("Ajouter un mot ou une expression", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(term, { term = it }, Modifier.fillMaxWidth().testTag("word_term"), label = { Text("En anglais") }, singleLine = true)
        OutlinedTextField(tr, { tr = it }, Modifier.fillMaxWidth().testTag("word_translation"), label = { Text("Traduction") }, singleLine = true)
        OutlinedTextField(def, { def = it }, Modifier.fillMaxWidth(), label = { Text("Définition (facultatif)") })
        OutlinedTextField(ex, { ex = it }, Modifier.fillMaxWidth(), label = { Text("Exemple (facultatif)") })
        if (lists.isNotEmpty()) {
            Text("Ajouter à la liste :", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                lists.take(3).forEach { l -> FilterChip(listId == l.id, { listId = if (listId == l.id) null else l.id }, { Text(l.name, maxLines = 1) }) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onSave(term, tr, def, ex, listId) }, enabled = term.isNotBlank() && tr.isNotBlank(), modifier = Modifier.testTag("save_word")) { Text("Ajouter") }
            TextButton(onClick = onCancel) { Text("Annuler") }
        }
    }
}

@Composable
internal fun ChooseListDialog(word: VocabularyItem, lists: List<VocabularyList>, onDismiss: () -> Unit, onChoose: (Long) -> Unit, onCreateList: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Ajouter « ${word.term} »") },
        text = {
            Column {
                if (lists.isEmpty()) Text("Vous n'avez pas encore de liste personnelle.")
                lists.forEach { l ->
                    Text(l.name + if (l.items.any { it.id == word.id }) "  ✓" else "", Modifier.fillMaxWidth().clickable { onChoose(l.id) }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onCreateList) { Text("Créer une liste") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } })
}
