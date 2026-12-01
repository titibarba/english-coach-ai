package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.model.LearningModule.ADVANCED_CONVERSATION
import com.englishcoachai.core.model.LearningModule.CANADIAN_FINANCE
import com.englishcoachai.core.model.LearningModule.EVERYDAY
import com.englishcoachai.core.model.LearningModule.PROFESSIONAL

data class WeekPlan(
    val week: Int,
    val title: String,
    val primaryModule: LearningModule,
    val topics: List<String>,
    val grammarFocus: String,
)

/**
 * Trame de référence du programme initial de 12 semaines.
 * Le moteur pédagogique (phase 3) la personnalise selon le profil de positionnement.
 */
object ProgramBlueprint {
    const val INITIAL_WEEKS = 12

    val weeks: List<WeekPlan> = listOf(
        WeekPlan(1, "Se présenter avec aisance", EVERYDAY, listOf("Présentations", "Famille et activités"), "Present simple"),
        WeekPlan(2, "Conversations du quotidien", EVERYDAY, listOf("Conversations courantes", "Restaurants", "Voyages"), "Present continuous"),
        WeekPlan(3, "Votre rôle professionnel", PROFESSIONAL, listOf("Présentation professionnelle", "Situations quotidiennes au bureau"), "Past simple"),
        WeekPlan(4, "Téléphone et courriels", PROFESSIONAL, listOf("Conversations téléphoniques", "Courriels"), "Present perfect"),
        WeekPlan(5, "Les bases du financement", CANADIAN_FINANCE, listOf("Mortgage financing", "Down payment", "Fixed vs variable rate"), "Future forms"),
        WeekPlan(6, "Renouvellement et refinancement", CANADIAN_FINANCE, listOf("Mortgage renewal", "Refinancing", "Home equity"), "Conditionals"),
        WeekPlan(7, "Réunions efficaces", PROFESSIONAL, listOf("Réunions", "Présentations"), "Modal verbs"),
        WeekPlan(8, "Qualification hypothécaire", CANADIAN_FINANCE, listOf("GDS / TDS ratios", "Credit score", "CMHC insurance"), "Prepositions & articles"),
        WeekPlan(9, "Relation client", PROFESSIONAL, listOf("Relations avec les clients", "Gestion des objections"), "Phrasal verbs"),
        WeekPlan(10, "Expliquer une recommandation", ADVANCED_CONVERSATION, listOf("Présentation d'analyses financières", "Explication de recommandations"), "Construction des phrases"),
        WeekPlan(11, "Négocier et argumenter", ADVANCED_CONVERSATION, listOf("Négociations commerciales", "Argumentation", "Communication avec des gestionnaires"), "Révision ciblée des erreurs"),
        WeekPlan(12, "Consolidation et réévaluation", ADVANCED_CONVERSATION, listOf("Réunion professionnelle complète", "Simulation client complète"), "Réévaluation du niveau"),
    )
}
