package com.englishcoachai.core.evaluation

import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.Skill

/** Niveaux couverts par le test objectif. C2 n'est pas mesuré : le résultat maximal est C1. */
val MEASURED_LEVELS = listOf(CefrLevel.A1, CefrLevel.A2, CefrLevel.B1, CefrLevel.B2, CefrLevel.C1)

/** Question à choix multiple. [stimulusId] regroupe les questions d'un même texte ou extrait audio. */
data class PlacementItem(
    val id: String,
    val skill: Skill,
    val level: CefrLevel,
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val topic: String,
    val stimulusId: String? = null,
)

/** Texte (compréhension écrite) ou script lu par synthèse vocale (compréhension orale). */
data class Stimulus(val id: String, val skill: Skill, val level: CefrLevel, val text: String, val speechRate: Float = 1f)

/** Énoncé « Je peux… » d'auto-évaluation. */
data class CanDoStatement(val id: String, val skill: Skill, val level: CefrLevel, val textFr: String)

data class SkillResult(
    val skill: Skill,
    /** null = compétence non évaluée (ex. synthèse vocale indisponible). */
    val level: CefrLevel?,
    /** 0 à 100. */
    val score: Float,
    val method: AssessmentMethod,
    val correct: Int = 0,
    val answered: Int = 0,
    val missedTopics: List<String> = emptyList(),
    /** Vrai si l'auto-évaluation a été abaissée par la règle de plafonnement. */
    val capped: Boolean = false,
    /** Faux si même le niveau A1 n'est pas validé : A1 est alors un plancher, pas un acquis. */
    val levelReached: Boolean = true,
)

data class PlacementResult(
    val skills: List<SkillResult>,
    /** Niveau de travail : médiane basse des compétences mesurées par test. Sert à adapter les cours. */
    val workingLevel: CefrLevel?,
    /** Niveau global : volontairement null tant que l'oral n'est pas mesuré objectivement. */
    val globalLevel: CefrLevel?,
    val globalLevelReasonFr: String,
    /** Compétences prioritaires (les plus faibles), de la plus faible à la moins faible. */
    val focusSkills: List<Skill>,
    val weakGrammarTopics: List<String>,
    val writingSample: String,
)
