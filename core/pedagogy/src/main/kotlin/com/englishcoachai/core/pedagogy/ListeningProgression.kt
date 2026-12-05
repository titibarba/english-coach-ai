package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.ListeningExercise
import com.englishcoachai.core.model.ListeningResult

data class ListeningRecommendation(val exercise: ListeningExercise, val reasonFr: String)

/**
 * Progression automatique en compréhension orale :
 * - point de départ : le niveau de travail (A2 par défaut), borné à la bibliothèque disponible ;
 * - ajustement par les 3 derniers résultats : moyenne ≥ 80 % → niveau supérieur ; < 50 % → niveau inférieur ;
 * - dans un niveau : vitesse lente, puis normale, puis rapide ; un extrait est « acquis » à partir de 67 %.
 */
object ListeningProgression {
    const val MASTERED = 0.67f

    fun currentLevel(available: List<CefrLevel>, workingLevel: CefrLevel?, recent: List<ListeningResult>): CefrLevel {
        val levels = available.distinct().sorted()
        require(levels.isNotEmpty())
        val start = (workingLevel ?: CefrLevel.A2).let { w -> levels.lastOrNull { it <= w } ?: levels.first() }
        val last3 = recent.sortedByDescending { it.atMillis }.take(3)
        if (last3.size < 3) return last3.firstOrNull()?.level?.let { l -> levels.lastOrNull { it <= l } } ?: start
        val reference = last3.first().level.let { l -> levels.lastOrNull { it <= l } ?: start }
        val avg = last3.map { it.score }.average()
        val i = levels.indexOf(reference)
        return when {
            avg >= 0.8 -> levels.getOrElse(i + 1) { reference }
            avg < 0.5 -> levels.getOrElse(i - 1) { reference }
            else -> reference
        }
    }

    fun recommend(exercises: List<ListeningExercise>, workingLevel: CefrLevel?, recent: List<ListeningResult>): ListeningRecommendation? {
        if (exercises.isEmpty()) return null
        val level = currentLevel(exercises.map { it.level }, workingLevel, recent)
        val ordered = exercises.sortedWith(compareBy({ it.level }, { it.speed.ordinal }, { it.code }))
        val atLevel = ordered.filter { it.level == level }
        val next = atLevel.firstOrNull { (it.bestScore ?: 0f) < MASTERED }
            ?: ordered.firstOrNull { it.level > level && (it.bestScore ?: 0f) < MASTERED }
            ?: ordered.minBy { it.bestScore ?: 0f }
        val reason = when {
            recent.isEmpty() -> "Point de départ adapté à votre niveau de travail."
            next.level > level -> "Niveau ${level.code} acquis : on passe au niveau ${next.level.code}."
            next.level == level -> "Niveau ${level.code}, vitesse ${next.speed.labelFr.lowercase()}."
            else -> "Révision d'un extrait à consolider."
        }
        return ListeningRecommendation(next, reason)
    }
}
