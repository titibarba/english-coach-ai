package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.entity.LearningGoalEntity
import com.englishcoachai.core.database.entity.UserProfileEntity
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.model.Skill
import com.englishcoachai.core.model.SkillLevel
import com.englishcoachai.core.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(
    private val dao: UserDao,
    private val clock: AppClock,
    private val prefs: UserPreferencesDataSource,
) {
    private val mutex = Mutex()

    val profile: Flow<UserProfile?> = dao.observePrimary().map { it?.toModel() }

    /** Identifiant du profil principal, créé au besoin (le parcours d'accueil complet arrive en phase 2). */
    suspend fun ensureProfileId(): Long = mutex.withLock {
        dao.getPrimary()?.id ?: dao.insert(
            UserProfileEntity(displayName = "", createdAt = clock.nowMillis(), updatedAt = clock.nowMillis())
        )
    }

    suspend fun updateProfile(displayName: String, occupation: String, dailyGoalMinutes: Int, daysPerWeek: Int) {
        val id = ensureProfileId()
        val current = dao.getPrimary() ?: return
        check(current.id == id)
        dao.update(
            current.copy(
                displayName = displayName.trim(), occupation = occupation.trim(),
                dailyGoalMinutes = dailyGoalMinutes.coerceIn(5, 120), daysPerWeek = daysPerWeek.coerceIn(1, 7),
                updatedAt = clock.nowMillis(),
            )
        )
    }

    /**
     * Niveau par compétence. Une compétence jamais évaluée reste « non évaluée » (niveau null) :
     * aucun niveau n'est attribué par défaut ou par extrapolation.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val skillLevels: Flow<List<SkillLevel>> = dao.observePrimary().filterNotNull().flatMapLatest { user ->
        dao.observeLatestLevels(user.id).map { rows ->
            val bySkill = rows.associateBy { it.skill }
            Skill.entries.map { s -> bySkill[s].let { SkillLevel(s, it?.level, it?.score, it?.assessedAt, it?.method) } }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val goals: Flow<List<String>> = dao.observePrimary().filterNotNull().flatMapLatest { u ->
        dao.observeGoals(u.id).map { l -> l.map { it.title } }
    }

    /** Termine l'accueil : profil, objectifs choisis et drapeau d'accueil, enregistrés ensemble. */
    suspend fun completeOnboarding(displayName: String, occupation: String, dailyGoalMinutes: Int, daysPerWeek: Int, goals: List<String>) {
        updateProfile(displayName, occupation, dailyGoalMinutes, daysPerWeek)
        val id = ensureProfileId()
        val now = clock.nowMillis()
        dao.replaceGoals(id, goals.distinct().map { LearningGoalEntity(userId = id, title = it, createdAt = now) })
        prefs.setOnboardingCompleted(true)
    }
}
