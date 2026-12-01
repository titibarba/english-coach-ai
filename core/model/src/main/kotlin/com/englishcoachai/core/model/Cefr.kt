package com.englishcoachai.core.model

/** Échelle du Cadre européen commun de référence pour les langues. */
enum class CefrLevel(val code: String, val labelFr: String) {
    A1("A1", "Débutant"),
    A2("A2", "Élémentaire"),
    B1("B1", "Intermédiaire"),
    B2("B2", "Intermédiaire avancé"),
    C1("C1", "Avancé"),
    C2("C2", "Maîtrise");
}

/** Compétences évaluées séparément (aucun niveau global tiré d'un seul test écrit). */
enum class Skill(val labelFr: String) {
    READING("Compréhension écrite"),
    LISTENING("Compréhension orale"),
    WRITING("Expression écrite"),
    SPEAKING("Expression orale"),
    GRAMMAR("Grammaire"),
    VOCABULARY("Vocabulaire"),
    PRONUNCIATION("Prononciation"),
    FLUENCY("Fluidité"),
}

data class SkillLevel(
    val skill: Skill,
    val level: CefrLevel?,
    val score: Float?,
    val assessedAtMillis: Long?,
    val method: AssessmentMethod? = null,
)

/** Comment un niveau a été obtenu : la méthode est toujours affichée à côté du niveau. */
enum class AssessmentMethod(val labelFr: String) {
    TEST("Mesuré par test"),
    SELF_ASSESSMENT("Auto-évaluation"),
    AI_EVALUATION("Évalué par l'IA"),
}
