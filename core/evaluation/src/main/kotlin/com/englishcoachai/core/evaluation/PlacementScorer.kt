package com.englishcoachai.core.evaluation

import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.Skill

/**
 * Notation du test de positionnement.
 *
 * Règles (conçues pour ne jamais surévaluer) :
 * - Un niveau est validé avec au moins 2/3 de bonnes réponses ; tous les niveaux inférieurs doivent l'être aussi.
 * - Le test d'une compétence s'arrête au premier niveau échoué ([shouldContinueAfter]).
 * - Le niveau maximal mesurable est C1 : C2 n'est jamais attribué par ce test.
 * - L'auto-évaluation est plafonnée au meilleur niveau de compréhension mesuré (les compétences productives
 *   dépassent rarement les compétences réceptives).
 * - Aucun niveau global n'est attribué tant que l'expression orale n'est pas mesurée objectivement.
 */
object PlacementScorer {
    val OBJECTIVE_SKILLS = listOf(Skill.VOCABULARY, Skill.GRAMMAR, Skill.READING, Skill.LISTENING)
    val SELF_ASSESSED_SKILLS = listOf(Skill.WRITING, Skill.SPEAKING, Skill.PRONUNCIATION, Skill.FLUENCY)

    fun passes(correct: Int, total: Int): Boolean = total > 0 && correct * 3 >= total * 2

    /** Faut-il présenter le niveau suivant après avoir répondu aux questions de [level] ? */
    fun shouldContinueAfter(skill: Skill, level: CefrLevel, answers: Map<String, Int>): Boolean {
        val items = PlacementBank.objectiveItems(skill).filter { it.level == level }
        val correct = items.count { answers[it.id] == it.answerIndex }
        return passes(correct, items.size) && level != MEASURED_LEVELS.last()
    }

    fun scoreObjective(skill: Skill, answers: Map<String, Int>, bank: List<PlacementItem> = PlacementBank.objectiveItems(skill)): SkillResult {
        val administered = bank.filter { it.id in answers }
        if (administered.isEmpty()) return SkillResult(skill, null, 0f, AssessmentMethod.TEST)
        var passed = 0
        var partial = 0f
        for (level in MEASURED_LEVELS) {
            val items = bank.filter { it.level == level }
            if (items.none { it.id in answers }) break
            val correct = items.count { answers[it.id] == it.answerIndex }
            if (passes(correct, items.size)) passed++ else { partial = correct / items.size.toFloat(); break }
        }
        val level = if (passed == 0) CefrLevel.A1 else MEASURED_LEVELS[passed - 1]
        val score = ((passed + partial) / MEASURED_LEVELS.size * 100f).coerceIn(0f, 100f)
        return SkillResult(
            skill = skill, level = level, score = score, method = AssessmentMethod.TEST,
            correct = administered.count { answers[it.id] == it.answerIndex }, answered = administered.size,
            missedTopics = administered.filter { answers[it.id] != it.answerIndex }.map { it.topic }.distinct(),
            levelReached = passed > 0,
        )
    }

    /** Faut-il présenter les énoncés du niveau suivant en auto-évaluation ? */
    fun shouldContinueSelf(skill: Skill, level: CefrLevel, yes: Set<String>): Boolean =
        PlacementBank.canDo.filter { it.skill == skill && it.level == level }.all { it.id in yes } && level != MEASURED_LEVELS.last()

    fun scoreSelf(skill: Skill, yes: Set<String>, cap: CefrLevel?): SkillResult {
        val statements = PlacementBank.canDo.filter { it.skill == skill }
        var passed = 0
        for (level in MEASURED_LEVELS) {
            val s = statements.filter { it.level == level }
            if (s.isNotEmpty() && s.all { it.id in yes }) passed++ else break
        }
        var level = if (passed == 0) CefrLevel.A1 else MEASURED_LEVELS[passed - 1]
        var capped = false
        if (cap != null && level > cap) { level = cap; capped = true }
        val effective = if (passed == 0) 0 else MEASURED_LEVELS.indexOf(level) + 1
        return SkillResult(skill, level, effective / MEASURED_LEVELS.size.toFloat() * 100f, AssessmentMethod.SELF_ASSESSMENT, capped = capped, levelReached = passed > 0)
    }

    fun result(objectiveAnswers: Map<String, Int>, selfYes: Set<String>, writingSample: String): PlacementResult {
        val objective = OBJECTIVE_SKILLS.map { scoreObjective(it, objectiveAnswers) }
        val measured = objective.filter { it.level != null }
        val receptive = measured.filter { it.skill == Skill.READING || it.skill == Skill.LISTENING }
        val cap = (receptive.ifEmpty { measured }).mapNotNull { it.level }.maxOrNull()
        val self = SELF_ASSESSED_SKILLS.map { scoreSelf(it, selfYes, cap) }
        val all = objective + self

        val sortedLevels = measured.mapNotNull { it.level }.sorted()
        val working = sortedLevels.getOrNull((sortedLevels.size - 1) / 2)
        val focus = all.filter { it.level != null }
            .sortedWith(compareBy<SkillResult>({ it.level }, { it.score }))
            .take(3).map { it.skill }
        val weakTopics = objective.first { it.skill == Skill.GRAMMAR }.missedTopics

        return PlacementResult(
            skills = all, workingLevel = working, globalLevel = null,
            globalLevelReasonFr = "Aucun niveau global n'est attribué : l'expression orale, la prononciation et la fluidité " +
                "doivent d'abord être mesurées par enregistrement vocal. Votre profil est détaillé par compétence.",
            focusSkills = focus, weakGrammarTopics = weakTopics, writingSample = writingSample.trim(),
        )
    }
}
