package com.englishcoachai.core.data

import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.model.GrammarTopic
import com.englishcoachai.core.model.ProfessionalScenario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContentRepository @Inject constructor(private val dao: ContentDao) {
    val scenarios: Flow<List<ProfessionalScenario>> = dao.observeScenarios().map { l -> l.map { it.toModel() } }
    val grammarTopics: Flow<List<GrammarTopic>> = dao.observeGrammarTopics().map { l -> l.map { GrammarTopic(it.topic, it.count) } }
    suspend fun scenario(id: Long): ProfessionalScenario? = dao.getScenario(id)?.toModel()
    suspend fun scenarioBrief(id: Long): String? = dao.getScenario(id)?.rolePlayBrief
}
