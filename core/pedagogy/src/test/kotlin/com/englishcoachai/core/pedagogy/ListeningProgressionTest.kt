package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.EnglishAccent
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.model.ListeningExercise
import com.englishcoachai.core.model.ListeningResult
import com.englishcoachai.core.model.ListeningSpeed
import org.junit.Assert.assertEquals
import org.junit.Test

class ListeningProgressionTest {
    private fun ex(code: String, level: CefrLevel, speed: ListeningSpeed, best: Float? = null) =
        ListeningExercise(0, code, code, emptyList(), speed, EnglishAccent.CANADIAN, level, LearningModule.EVERYDAY, emptyList(), best)

    private val bank = listOf(CefrLevel.A2, CefrLevel.B1, CefrLevel.B2).flatMap { l ->
        ListeningSpeed.entries.map { s -> ex("${l.code}-${s.name}", l, s) }
    }
    private fun r(level: CefrLevel, score: Float, t: Long) = ListeningResult("x", level, score, t)

    @Test fun `starts at working level with slow speed`() {
        val rec = ListeningProgression.recommend(bank, CefrLevel.B1, emptyList())!!
        assertEquals("B1-SLOW", rec.exercise.code)
        assertEquals("A2-SLOW", ListeningProgression.recommend(bank, null, emptyList())!!.exercise.code)
        assertEquals("C1 indisponible : niveau le plus proche", CefrLevel.B2, ListeningProgression.currentLevel(bank.map { it.level }, CefrLevel.C2, emptyList()))
    }

    @Test fun `mastered speeds lead to the next speed then the next level`() {
        val done = bank.map { if (it.code == "B1-SLOW") it.copy(bestScore = 1f) else it }
        assertEquals("B1-NORMAL", ListeningProgression.recommend(done, CefrLevel.B1, emptyList())!!.exercise.code)
        val allB1 = bank.map { if (it.level == CefrLevel.B1) it.copy(bestScore = 0.8f) else it }
        assertEquals("B2-SLOW", ListeningProgression.recommend(allB1, CefrLevel.B1, emptyList())!!.exercise.code)
    }

    @Test fun `good results move up, poor results move down`() {
        val up = listOf(r(CefrLevel.B1, 1f, 1), r(CefrLevel.B1, 0.9f, 2), r(CefrLevel.B1, 0.8f, 3))
        assertEquals(CefrLevel.B2, ListeningProgression.currentLevel(bank.map { it.level }, CefrLevel.B1, up))
        val down = listOf(r(CefrLevel.B1, 0.3f, 1), r(CefrLevel.B1, 0.33f, 2), r(CefrLevel.B1, 0.4f, 3))
        assertEquals(CefrLevel.A2, ListeningProgression.currentLevel(bank.map { it.level }, CefrLevel.B1, down))
        val mixed = listOf(r(CefrLevel.B1, 0.67f, 1), r(CefrLevel.B1, 0.6f, 2), r(CefrLevel.B1, 0.7f, 3))
        assertEquals(CefrLevel.B1, ListeningProgression.currentLevel(bank.map { it.level }, CefrLevel.A2, mixed))
    }
}
