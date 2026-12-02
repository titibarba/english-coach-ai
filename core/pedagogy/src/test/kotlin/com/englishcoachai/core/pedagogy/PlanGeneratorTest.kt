package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.model.GrammarExerciseType
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.Skill
import com.englishcoachai.core.model.TutorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGeneratorTest {
    @Test fun `twelve weeks of daily lessons following the blueprint`() {
        val plan = PlanGenerator.generate(PlanInput(daysPerWeek = 5))
        assertEquals(60, plan.size)
        assertEquals(ProgramBlueprint.weeks.map { it.primaryModule }, plan.filter { it.day == 1 }.map { it.module })
        plan.forEach { l ->
            assertEquals(SegmentType.entries.toList(), l.steps.map { it.type })
            assertTrue(l.steps.first { it.type == SegmentType.GRAMMAR }.grammarTopic in PlanGenerator.GRAMMAR_TOPICS)
        }
        assertTrue("les 5 modules sont couverts", LearningModule.entries.filter { it != LearningModule.GRAMMAR }.all { m -> plan.any { it.module == m } })
    }

    @Test fun `generation is deterministic`() {
        val i = PlanInput(CefrLevel.B1, listOf(Skill.LISTENING), listOf("Prepositions"))
        assertEquals(PlanGenerator.generate(i), PlanGenerator.generate(i))
    }

    @Test fun `content level follows working level with a capped stretch`() {
        assertEquals(CefrLevel.B1, PlanGenerator.targetLevel(PlanInput(CefrLevel.B1), 3))
        assertEquals(CefrLevel.B2, PlanGenerator.targetLevel(PlanInput(CefrLevel.B1), 9))
        assertEquals(CefrLevel.C1, PlanGenerator.targetLevel(PlanInput(CefrLevel.C1), 12))
        assertEquals(PlanGenerator.DEFAULT_LEVEL, PlanGenerator.targetLevel(PlanInput(), 1))
    }

    @Test fun `weak grammar topics appear often`() {
        val plan = PlanGenerator.generate(PlanInput(weakGrammarTopics = listOf("Prepositions", "Articles")))
        val topics = plan.map { l -> l.steps.first { it.type == SegmentType.GRAMMAR }.grammarTopic }
        val share = topics.count { it == "Prepositions" || it == "Articles" } / topics.size.toFloat()
        assertTrue("part des points faibles : $share", share >= 0.4f)
    }

    @Test fun `listening focus adds listening conversations`() {
        val with = PlanGenerator.generate(PlanInput(focusSkills = listOf(Skill.LISTENING)))
        val without = PlanGenerator.generate(PlanInput())
        fun count(p: List<com.englishcoachai.core.model.LessonPlanItem>) = p.count { l -> l.steps.any { it.tutorMode == TutorMode.LISTENING } }
        assertTrue(count(with) > count(without))
    }

    @Test fun `resume from a later week and extend beyond twelve`() {
        val rest = PlanGenerator.generate(PlanInput(daysPerWeek = 3), fromWeek = 5)
        assertEquals(8 * 3, rest.size); assertEquals(5, rest.first().week)
        val ext = PlanGenerator.extension(PlanInput(focusSkills = listOf(Skill.GRAMMAR)), fromWeek = 13)
        assertEquals((13..16).toList(), ext.map { it.week }.distinct())
        assertTrue(ext.all { it.module == LearningModule.GRAMMAR && it.title.startsWith("Renforcement") })
    }

    @Test fun `timing keeps only steps present in the chosen duration`() {
        val steps = PlanGenerator.generate(PlanInput()).first().steps
        assertEquals(listOf(SegmentType.VOCABULARY, SegmentType.CONVERSATION, SegmentType.REVIEW), LessonTiming.steps(steps, 10).map { it.first.type })
        assertEquals(30, LessonTiming.steps(steps, 30).sumOf { it.second })
    }

    private fun ex(id: Long, topic: String, type: GrammarExerciseType = GrammarExerciseType.MULTIPLE_CHOICE, answer: String = "a") =
        GrammarExercise(id, "C$id", topic, CefrLevel.B1, type, "It ___ fine.", listOf("a", "b"), answer, "fr")

    @Test fun `answer checking is tolerant on form but strict on content`() {
        val e = ex(1, "Prepositions", GrammarExerciseType.CORRECT_SENTENCE, "It depends on your credit score.|It depends upon your credit score.")
        assertTrue(GrammarChecker.isCorrect(e, "  it depends on your credit score "))
        assertTrue(GrammarChecker.isCorrect(e, "It depends upon your credit score!"))
        assertFalse(GrammarChecker.isCorrect(e, "It depends of your credit score."))
        assertTrue(GrammarChecker.isCorrect(ex(2, "Articles", answer = "a"), "a"))
        assertEquals("It b fine.", GrammarChecker.filled(ex(3, "x"), "b"))
        assertEquals(MistakeCategory.PREPOSITION, GrammarChecker.category("Prepositions"))
    }

    @Test fun `selector prioritises missed exercises and mixes remedial topics`() {
        val all = (1L..6).map { ex(it, "Past simple") } + (7L..10).map { ex(it, "Prepositions") }
        val sel = ExerciseSelector.select(all, "Past simple", listOf("Prepositions"), missedIds = setOf(5L, 9L), count = 5, seed = 1)
        assertEquals(5, sel.size); assertEquals(5, sel.toSet().size)
        assertEquals(5L, sel.first().id)
        assertTrue(sel.any { it.id == 9L })
        assertTrue(sel.count { it.topic == "Past simple" } >= 3)
    }
}
