package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.dao.VocabularyDao
import com.englishcoachai.core.model.DailyActivity
import com.englishcoachai.core.model.DashboardStats
import com.englishcoachai.core.model.UserMistake
import com.englishcoachai.core.pedagogy.Consistency
import com.englishcoachai.core.pedagogy.ConsistencyCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ChartPeriod(val days: Int, val labelFr: String) {
    WEEK(7, "7 jours"), MONTH(30, "30 jours"), QUARTER(90, "90 jours"), YEAR(365, "1 an")
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ProgressRepository @Inject constructor(
    private val activityDao: ActivityDao,
    private val vocabularyDao: VocabularyDao,
    private val contentDao: ContentDao,
    private val users: UserRepository,
    private val clock: AppClock,
) {
    private val userId: Flow<Long> = users.profile.filterNotNull().map { it.id }

    val dashboardStats: Flow<DashboardStats> = userId.flatMapLatest { id ->
        combine(
            activityDao.observeAllActivity(id),
            contentDao.observeCompletedCount(id),
            vocabularyDao.observeLearnedCount(),
            vocabularyDao.observeMasteredCount(),
            vocabularyDao.observeOverdueCount(clock.nowMillis()),
        ) { activity, lessons, learned, mastered, due ->
            val today = clock.todayEpochDay()
            val practiced = activity.filter { it.secondsSpent > 0 }
            DashboardStats(
                lessonsCompleted = lessons,
                totalSeconds = activity.sumOf { it.secondsSpent.toLong() },
                practiceDays = practiced.size,
                wordsLearned = learned,
                wordsMastered = mastered,
                wordsDue = due,
                todaySeconds = activity.firstOrNull { it.epochDay == today }?.secondsSpent ?: 0,
                daysPracticedThisWeek = practiced.count { it.epochDay > today - 7 },
            )
        }
    }

    val consistency: Flow<Consistency> = userId.flatMapLatest { activityDao.observeAllActivity(it) }.map { rows ->
        ConsistencyCalculator.compute(rows.filter { it.secondsSpent > 0 }.map { it.epochDay }.toSet(), clock.todayEpochDay())
    }

    /** Série quotidienne complète (jours sans pratique = 0) pour les graphiques. */
    fun series(period: ChartPeriod): Flow<List<DailyActivity>> = userId.flatMapLatest { id ->
        val today = clock.todayEpochDay()
        val from = today - period.days + 1
        activityDao.observeActivitySince(id, from).map { rows ->
            val byDay = rows.associateBy { it.epochDay }
            (from..today).map { d -> byDay[d]?.toModel() ?: DailyActivity(d, 0, 0, 0, 0) }
        }
    }

    fun recurringMistakes(limit: Int = 20): Flow<List<UserMistake>> =
        userId.flatMapLatest { activityDao.observeRecurringMistakes(it, limit) }.map { l -> l.map { it.toModel() } }
}
