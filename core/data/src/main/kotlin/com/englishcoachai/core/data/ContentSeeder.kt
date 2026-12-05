package com.englishcoachai.core.data

import android.content.Context
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.dao.VocabularyDao
import com.englishcoachai.core.database.entity.GrammarExerciseEntity
import com.englishcoachai.core.database.entity.ListeningExerciseEntity
import com.englishcoachai.core.database.entity.ProfessionalScenarioEntity
import com.englishcoachai.core.database.entity.VocabularyItemEntity
import com.englishcoachai.core.database.entity.VocabularyListEntity
import com.englishcoachai.core.database.entity.VocabularyListItemCrossRef
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.VocabularyCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable internal data class VocabSeed(val term: String, val fr: String, val def: String, val ipa: String, val ex: String, val exFr: String = "", val level: String, val cat: String)
@Serializable internal data class ScenarioSeed(val code: String, val title: String, val description: String, val goal: String, val brief: String, val mode: String, val level: String, val criteria: List<String>)
@Serializable internal data class ListeningQuestionSeed(val q: String, val o: List<String>, val a: Int)
@Serializable internal data class ListeningSeed(val code: String, val title: String, val level: String, val speed: String, val accent: String, val module: String, val lines: List<String>, val questions: List<ListeningQuestionSeed>)
@Serializable internal data class StoredListeningQuestion(val q: String, val o: List<String>, val a: Int)

@Serializable internal data class GrammarSeed(val code: String, val topic: String, val level: String, val type: String, val prompt: String, val options: List<String>, val answer: String, val fr: String)

/**
 * Charge la bibliothèque de contenu embarquée (fonctionne hors ligne). Idempotent : les contenus sont
 * identifiés par un code ou un terme unique, et la progression de l'utilisateur n'est jamais écrasée.
 */
@Singleton
class ContentSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vocabularyDao: VocabularyDao,
    private val contentDao: ContentDao,
    private val prefs: UserPreferencesDataSource,
    private val clock: AppClock,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfNeeded() {
        if (prefs.preferences.first().contentSeedVersion >= CONTENT_VERSION) return
        seed()
        prefs.setContentSeedVersion(CONTENT_VERSION)
    }

    internal suspend fun seed() {
        val vocab = read<List<VocabSeed>>("seed/vocabulary.json").map {
            VocabularyItemEntity(
                term = it.term, translationFr = it.fr, definition = it.def, ipa = it.ipa, example = it.ex, exampleFr = it.exFr,
                level = CefrLevel.valueOf(it.level), category = VocabularyCategory.valueOf(it.cat),
            )
        }
        vocabularyDao.insertIgnore(vocab)
        val listId = vocabularyDao.getListByName(FINANCE_LIST)?.id
            ?: vocabularyDao.insertList(VocabularyListEntity(name = FINANCE_LIST, isSystem = true, createdAt = clock.nowMillis()))
        vocabularyDao.observe(VocabularyCategory.FINANCE, "").first().forEach { vocabularyDao.addToList(VocabularyListItemCrossRef(listId, it.id)) }

        contentDao.insertScenarios(read<List<ScenarioSeed>>("seed/scenarios.json").map {
            ProfessionalScenarioEntity(
                code = it.code, title = it.title, description = it.description, userGoal = it.goal, rolePlayBrief = it.brief,
                mode = TutorMode.valueOf(it.mode), minLevel = CefrLevel.valueOf(it.level),
                evaluationCriteriaJson = json.encodeToString(it.criteria),
            )
        })
        contentDao.insertListening(read<List<ListeningSeed>>("seed/listening.json").map { l ->
            ListeningExerciseEntity(
                code = l.code, title = l.title, transcript = l.lines.joinToString("\n"), speed = l.speed, accent = l.accent,
                level = CefrLevel.valueOf(l.level), module = com.englishcoachai.core.model.LearningModule.valueOf(l.module),
                // Choix mélangés de façon déterministe : la bonne réponse n'est jamais toujours à la même place.
                questionsJson = json.encodeToString(l.questions.mapIndexed { i, q ->
                    val order = q.o.indices.shuffled(kotlin.random.Random(l.code.hashCode() * 31 + i))
                    StoredListeningQuestion(q.q, order.map { q.o[it] }, order.indexOf(q.a))
                }),
            )
        })
        contentDao.insertGrammar(read<List<GrammarSeed>>("seed/grammar.json").map {
            GrammarExerciseEntity(
                code = it.code, topic = it.topic, level = CefrLevel.valueOf(it.level), type = it.type, prompt = it.prompt,
                optionsJson = json.encodeToString(it.options), answer = it.answer, explanationFr = it.fr,
            )
        })
    }

    private inline fun <reified T> read(path: String): T =
        context.assets.open(path).bufferedReader().use { json.decodeFromString<T>(it.readText()) }

    companion object {
        const val CONTENT_VERSION = 3
        const val FINANCE_LIST = "Finance and Mortgage Vocabulary"
    }
}
