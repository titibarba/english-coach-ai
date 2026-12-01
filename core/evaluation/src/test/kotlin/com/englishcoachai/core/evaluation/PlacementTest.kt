package com.englishcoachai.core.evaluation

import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlacementTest {
    private val allObjective = PlacementScorer.OBJECTIVE_SKILLS.flatMap { PlacementBank.objectiveItems(it) }
    private fun perfect(items: List<PlacementItem> = allObjective) = items.associate { it.id to it.answerIndex }
    private fun wrong(item: PlacementItem) = (item.answerIndex + 1) % item.options.size

    @Test fun `bank is well formed`() {
        val ids = (allObjective.map { it.id } + PlacementBank.canDo.map { it.id })
        assertEquals("identifiants uniques", ids.size, ids.toSet().size)
        allObjective.forEach { i ->
            assertEquals(i.id, 4, i.options.size)
            assertEquals(i.id, 4, i.options.toSet().size)
            assertTrue(i.id, i.answerIndex in 0..3)
            i.stimulusId?.let { s -> assertEquals(i.id, i.level, PlacementBank.stimulus(s)!!.level) }
        }
        PlacementScorer.OBJECTIVE_SKILLS.forEach { s ->
            MEASURED_LEVELS.forEach { l ->
                val n = PlacementBank.objectiveItems(s).count { it.level == l }
                assertTrue("$s $l : $n questions", n >= 2)
            }
        }
        PlacementScorer.SELF_ASSESSED_SKILLS.forEach { s ->
            MEASURED_LEVELS.forEach { l -> assertTrue("$s $l", PlacementBank.canDo.any { it.skill == s && it.level == l }) }
        }
    }

    @Test fun `answer positions are spread to avoid a guessable pattern`() {
        val positions = allObjective.groupingBy { it.answerIndex }.eachCount()
        assertEquals(4, positions.size)
        positions.values.forEach { assertTrue(it >= allObjective.size / 8) }
    }

    @Test fun `perfect answers give C1 maximum, never C2`() {
        PlacementScorer.OBJECTIVE_SKILLS.forEach { s ->
            val r = PlacementScorer.scoreObjective(s, perfect())
            assertEquals(CefrLevel.C1, r.level); assertEquals(100f, r.score, 0.01f)
        }
    }

    @Test fun `level requires two thirds correct`() {
        assertTrue(PlacementScorer.passes(2, 3)); assertFalse(PlacementScorer.passes(1, 3))
        assertTrue(PlacementScorer.passes(2, 2)); assertFalse(PlacementScorer.passes(1, 2))
    }

    @Test fun `failing a level stops at the previous one`() {
        val items = PlacementBank.grammar
        val answers = items.filter { it.level <= CefrLevel.B1 }.associate { it.id to it.answerIndex } +
            items.filter { it.level == CefrLevel.B2 }.associate { it.id to wrong(it) } +
            items.filter { it.level == CefrLevel.C1 }.associate { it.id to it.answerIndex }
        val r = PlacementScorer.scoreObjective(Skill.GRAMMAR, answers)
        assertEquals("un C1 réussi ne compense pas un B2 échoué", CefrLevel.B1, r.level)
        assertTrue(r.missedTopics.isNotEmpty())
    }

    @Test fun `early stop rule`() {
        val a1 = PlacementBank.vocabulary.filter { it.level == CefrLevel.A1 }
        assertTrue(PlacementScorer.shouldContinueAfter(Skill.VOCABULARY, CefrLevel.A1, perfect(a1)))
        assertFalse(PlacementScorer.shouldContinueAfter(Skill.VOCABULARY, CefrLevel.A1, a1.associate { it.id to wrong(it) }))
        assertFalse(PlacementScorer.shouldContinueAfter(Skill.VOCABULARY, CefrLevel.C1, perfect()))
    }

    @Test fun `random guessing rarely exceeds A2`() {
        val rnd = Random(42)
        var aboveA2 = 0
        repeat(2000) {
            val answers = mutableMapOf<String, Int>()
            for (level in MEASURED_LEVELS) {
                PlacementBank.grammar.filter { it.level == level }.forEach { answers[it.id] = rnd.nextInt(4) }
                if (!PlacementScorer.shouldContinueAfter(Skill.GRAMMAR, level, answers)) break
            }
            if (PlacementScorer.scoreObjective(Skill.GRAMMAR, answers).level!! > CefrLevel.A2) aboveA2++
        }
        assertTrue("répondre au hasard : $aboveA2/2000 au-dessus de A2", aboveA2 < 20)
    }

    @Test fun `failing A1 is reported as not reached`() {
        val r = PlacementScorer.scoreObjective(Skill.GRAMMAR, PlacementBank.grammar.filter { it.level == CefrLevel.A1 }.associate { it.id to wrong(it) })
        assertEquals(CefrLevel.A1, r.level)
        assertFalse(r.levelReached)
        assertTrue(PlacementScorer.scoreObjective(Skill.GRAMMAR, perfect()).levelReached)
    }

    @Test fun `unanswered skill is not rated`() {
        val r = PlacementScorer.scoreObjective(Skill.LISTENING, emptyMap())
        assertNull(r.level)
    }

    @Test fun `self assessment is capped by measured comprehension`() {
        val yes = PlacementBank.canDo.map { it.id }.toSet()
        val answers = perfect(PlacementBank.reading.filter { it.level <= CefrLevel.B1 }) +
            perfect(PlacementBank.listening.filter { it.level <= CefrLevel.A2 }) +
            PlacementBank.reading.filter { it.level == CefrLevel.B2 }.associate { it.id to wrong(it) } +
            PlacementBank.listening.filter { it.level == CefrLevel.B1 }.associate { it.id to wrong(it) }
        val r = PlacementScorer.result(answers, yes, "")
        val speaking = r.skills.first { it.skill == Skill.SPEAKING }
        assertEquals(CefrLevel.B1, speaking.level)
        assertTrue(speaking.capped)
        assertEquals(AssessmentMethod.SELF_ASSESSMENT, speaking.method)
    }

    @Test fun `no global level and working level is the lower median`() {
        fun upTo(skill: Skill, max: CefrLevel) = PlacementBank.objectiveItems(skill).filter { it.level <= max }.associate { it.id to it.answerIndex } +
            PlacementBank.objectiveItems(skill).filter { it.level > max }.take(1).associate { it.id to wrong(it) }
        val answers = upTo(Skill.VOCABULARY, CefrLevel.B2) + upTo(Skill.GRAMMAR, CefrLevel.B1) +
            upTo(Skill.READING, CefrLevel.B2) + upTo(Skill.LISTENING, CefrLevel.A2)
        val r = PlacementScorer.result(answers, emptySet(), "Hello")
        assertNull(r.globalLevel)
        assertEquals(CefrLevel.B1, r.workingLevel) // A2, B1, B2, B2 -> médiane basse B1
        assertEquals(3, r.focusSkills.size)
        assertTrue(r.focusSkills.first() in PlacementScorer.SELF_ASSESSED_SKILLS + Skill.LISTENING)
    }
}
