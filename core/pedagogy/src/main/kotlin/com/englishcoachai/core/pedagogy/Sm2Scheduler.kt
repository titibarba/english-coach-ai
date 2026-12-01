package com.englishcoachai.core.pedagogy

import kotlin.math.roundToInt

/** État de répétition espacée d'un élément de vocabulaire. */
data class SrsState(
    val easeFactor: Double = DEFAULT_EASE,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
) {
    companion object {
        const val DEFAULT_EASE = 2.5
        const val MIN_EASE = 1.3
    }
}

/** Qualité de rappel proposée à l'utilisateur (échelle SM-2 de 0 à 5). */
enum class RecallQuality(val value: Int, val labelFr: String) {
    AGAIN(1, "À revoir"),
    HARD(3, "Difficile"),
    GOOD(4, "Bien"),
    EASY(5, "Facile"),
}

data class SrsResult(val state: SrsState, val nextReviewAtMillis: Long)

/**
 * Algorithme SM-2 (Wozniak, 1990).
 * Les éléments ratés reviennent le lendemain et voient leur facteur de facilité baisser ;
 * les éléments maîtrisés s'espacent de façon exponentielle.
 */
object Sm2Scheduler {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun review(state: SrsState, quality: Int, nowMillis: Long): SrsResult {
        require(quality in 0..5) { "La qualité SM-2 doit être entre 0 et 5" }
        val q = quality.toDouble()
        val newEase = (state.easeFactor + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))
            .coerceAtLeast(SrsState.MIN_EASE)
        val next = if (quality < 3) {
            SrsState(easeFactor = newEase, intervalDays = 1, repetitions = 0)
        } else {
            val interval = when (state.repetitions) {
                0 -> 1
                1 -> 6
                else -> (state.intervalDays * state.easeFactor).roundToInt().coerceAtLeast(1)
            }
            SrsState(easeFactor = newEase, intervalDays = interval, repetitions = state.repetitions + 1)
        }
        return SrsResult(next, nowMillis + next.intervalDays * DAY_MS)
    }
}
