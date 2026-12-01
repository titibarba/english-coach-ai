package com.englishcoachai.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Histogramme simple et lisible. Les longues périodes sont regroupées en barres hebdomadaires
 * ou mensuelles afin de rester lisibles sur un téléphone.
 */
@Composable
fun BarChart(values: List<Float>, startLabel: String, endLabel: String, summary: String, modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Column(modifier.semantics { contentDescription = summary }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val w = (slot * 0.7f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - w) / 2
                drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 3))
                val h = size.height * (v / max)
                if (h > 0) drawRoundRect(bar, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 3))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Regroupe une série quotidienne en paquets (7 jours pour 90 j, 30 jours pour 1 an). */
fun bucket(values: List<Float>, size: Int): List<Float> = if (size <= 1) values else values.chunked(size) { it.sum() }
