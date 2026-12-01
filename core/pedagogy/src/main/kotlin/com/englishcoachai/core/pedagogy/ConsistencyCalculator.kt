package com.englishcoachai.core.pedagogy

data class Consistency(
    val daysPracticedLast7: Int,
    val daysPracticedLast30: Int,
    val currentStreak: Int,
    val longestStreak: Int,
)

/**
 * Indicateurs de régularité. La série en cours ne tombe pas à zéro tant que la journée
 * n'est pas terminée, et l'interface met en avant la constance sur 30 jours plutôt que la série.
 */
object ConsistencyCalculator {
    fun compute(practicedEpochDays: Set<Long>, todayEpochDay: Long): Consistency {
        val last7 = (todayEpochDay - 6..todayEpochDay).count { it in practicedEpochDays }
        val last30 = (todayEpochDay - 29..todayEpochDay).count { it in practicedEpochDays }
        var day = if (todayEpochDay in practicedEpochDays) todayEpochDay else todayEpochDay - 1
        var current = 0
        while (day in practicedEpochDays) { current++; day-- }
        var longest = 0
        var run = 0
        var previous: Long? = null
        for (d in practicedEpochDays.sorted()) {
            run = if (previous != null && d == previous + 1) run + 1 else 1
            longest = maxOf(longest, run)
            previous = d
        }
        return Consistency(last7, last30, current, longest)
    }
}
