package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.SegmentType.CONVERSATION
import com.englishcoachai.core.model.SegmentType.GRAMMAR
import com.englishcoachai.core.model.SegmentType.PROFESSIONAL
import com.englishcoachai.core.model.SegmentType.REVIEW
import com.englishcoachai.core.model.SegmentType.VOCABULARY
import com.englishcoachai.core.model.SessionPlan
import com.englishcoachai.core.model.SessionSegment
import kotlin.math.floor

/** Génère la structure d'une séance quotidienne de durée configurable. */
object SessionPlanner {
    val PRESET_DURATIONS = listOf(10, 15, 30, 45)
    const val MIN_MINUTES = 5
    const val MAX_MINUTES = 120

    /** Répartition de référence (30 min) : 5 / 10 / 5 / 5 / 5. */
    private val referenceWeights = linkedMapOf(
        VOCABULARY to 5, CONVERSATION to 10, GRAMMAR to 5, PROFESSIONAL to 5, REVIEW to 5,
    )

    private val presets: Map<Int, List<Pair<SegmentType, Int>>> = mapOf(
        10 to listOf(VOCABULARY to 3, CONVERSATION to 5, REVIEW to 2),
        15 to listOf(VOCABULARY to 3, CONVERSATION to 6, GRAMMAR to 3, REVIEW to 3),
        30 to referenceWeights.toList(),
        45 to listOf(VOCABULARY to 8, CONVERSATION to 15, GRAMMAR to 7, PROFESSIONAL to 8, REVIEW to 7),
    )

    fun plan(totalMinutes: Int): SessionPlan {
        val minutes = totalMinutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
        val parts = presets[minutes] ?: proportional(minutes)
        return SessionPlan(minutes, parts.filter { it.second > 0 }.map { SessionSegment(it.first, it.second) })
    }

    /** Méthode du plus fort reste : la somme des segments vaut exactement la durée demandée. */
    private fun proportional(minutes: Int): List<Pair<SegmentType, Int>> {
        val total = referenceWeights.values.sum().toDouble()
        val raw = referenceWeights.map { (type, w) -> type to minutes * w / total }
        val floors = raw.map { it.first to floor(it.second).toInt() }.toMutableList()
        var remaining = minutes - floors.sumOf { it.second }
        raw.withIndex().sortedByDescending { it.value.second - floor(it.value.second) }.forEach { (i, _) ->
            if (remaining > 0) { floors[i] = floors[i].first to floors[i].second + 1; remaining-- }
        }
        return floors
    }
}
