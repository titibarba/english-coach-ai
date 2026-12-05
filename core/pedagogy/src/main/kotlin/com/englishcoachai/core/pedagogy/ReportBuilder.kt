package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.ConversationScore
import com.englishcoachai.core.model.DailyActivity
import com.englishcoachai.core.model.ListeningResult
import com.englishcoachai.core.model.PeriodReport
import com.englishcoachai.core.model.PronunciationAttemptSummary
import com.englishcoachai.core.model.UserMistake
import com.englishcoachai.core.model.WeeklyQuizResult
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Construit les bilans hebdomadaires et mensuels à partir des données brutes (logique pure, testable). */
object ReportBuilder {
    fun build(
        from: Long, to: Long,
        activity: List<DailyActivity>,
        listening: List<ListeningResult>,
        pronunciation: List<PronunciationAttemptSummary>,
        conversations: List<ConversationScore>,
        quizzes: List<WeeklyQuizResult>,
        mistakes: List<UserMistake>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PeriodReport {
        val length = to - from + 1
        val prevFrom = from - length; val prevTo = from - 1
        fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay()
        fun inRange(d: Long, a: Long, b: Long) = d in a..b
        val cur = activity.filter { inRange(it.epochDay, from, to) }
        val prev = activity.filter { inRange(it.epochDay, prevFrom, prevTo) }
        fun avg(v: List<Float>) = v.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        return PeriodReport(
            fromEpochDay = from, toEpochDay = to,
            totalSeconds = cur.sumOf { it.secondsSpent.toLong() }, previousTotalSeconds = prev.sumOf { it.secondsSpent.toLong() },
            daysPracticed = cur.count { it.secondsSpent > 0 }, previousDaysPracticed = prev.count { it.secondsSpent > 0 },
            lessonsCompleted = cur.sumOf { it.lessonsCompleted }, wordsReviewed = cur.sumOf { it.wordsReviewed },
            conversationSeconds = cur.sumOf { it.conversationSeconds.toLong() },
            listeningAverage = avg(listening.filter { inRange(day(it.atMillis), from, to) }.map { it.score }),
            previousListeningAverage = avg(listening.filter { inRange(day(it.atMillis), prevFrom, prevTo) }.map { it.score }),
            pronunciationAverage = avg(pronunciation.filter { inRange(day(it.createdAtMillis), from, to) }.map { it.matchRatio }),
            conversationScore = avg(conversations.filter { inRange(day(it.atMillis), from, to) }.map { it.average }),
            previousConversationScore = avg(conversations.filter { inRange(day(it.atMillis), prevFrom, prevTo) }.map { it.average }),
            weeklyQuizScore = avg(quizzes.filter { inRange(day(it.atMillis), from, to) }.map { it.score }),
            topMistakes = mistakes.filter { inRange(day(it.lastSeenAtMillis), from, to) }.sortedByDescending { it.occurrences }.take(5),
        )
    }

    /** Semaine en cours (lundi → aujourd'hui) et mois civil. */
    fun weekBounds(today: Long): Pair<Long, Long> {
        val d = LocalDate.ofEpochDay(today)
        return d.minusDays((d.dayOfWeek.value - 1).toLong()).toEpochDay() to today
    }

    fun monthBounds(year: Int, month: Int): Pair<Long, Long> {
        val first = LocalDate.of(year, month, 1)
        return first.toEpochDay() to first.plusMonths(1).minusDays(1).toEpochDay()
    }

    /** Écart lisible, sans culpabiliser : on présente les progrès, et une baisse sobrement. */
    fun trend(current: Float?, previous: Float?, unit: String = ""): String = when {
        current == null -> "—"
        previous == null -> "nouveau"
        current > previous -> "en hausse (+${fmt(current - previous)}$unit)"
        current < previous -> "en baisse (−${fmt(previous - current)}$unit)"
        else -> "stable"
    }

    private fun fmt(v: Float) = if (v >= 10 || v == v.roundToInt().toFloat()) v.roundToInt().toString() else "%.1f".format(Locale.CANADA_FRENCH, v)

    fun minutes(seconds: Long) = (seconds / 60).toInt()

    /** Version texte du rapport, pour le partage (courriel, notes). Aucune donnée personnelle autre que les résultats. */
    fun toText(title: String, r: PeriodReport): String = buildString {
        val f = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.CANADA_FRENCH)
        appendLine("$title — English Coach AI")
        appendLine("Du ${LocalDate.ofEpochDay(r.fromEpochDay).format(f)} au ${LocalDate.ofEpochDay(r.toEpochDay).format(f)}")
        appendLine()
        appendLine("Temps d'apprentissage : ${minutes(r.totalSeconds)} min (${trend(minutes(r.totalSeconds).toFloat(), minutes(r.previousTotalSeconds).toFloat(), " min")})")
        appendLine("Jours de pratique : ${r.daysPracticed}")
        appendLine("Cours terminés : ${r.lessonsCompleted} · mots révisés : ${r.wordsReviewed}")
        appendLine("Conversation : ${minutes(r.conversationSeconds)} min" + (r.conversationScore?.let { " · note moyenne %.1f / 5".format(Locale.CANADA_FRENCH, it) } ?: ""))
        r.listeningAverage?.let { appendLine("Compréhension orale : ${(it * 100).roundToInt()} % de bonnes réponses (${trend(it * 100, r.previousListeningAverage?.times(100), " pts")})") }
        r.pronunciationAverage?.let { appendLine("Intelligibilité (lecture à voix haute) : ${(it * 100).roundToInt()} %") }
        r.weeklyQuizScore?.let { appendLine("Évaluation hebdomadaire : ${(it * 100).roundToInt()} %") }
        if (r.topMistakes.isNotEmpty()) {
            appendLine(); appendLine("Erreurs à travailler :")
            r.topMistakes.forEach { appendLine("• ${it.original} → ${it.corrected} (${it.occurrences} fois)") }
        }
    }
}
