package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.ConversationScore
import com.englishcoachai.core.model.DailyActivity
import com.englishcoachai.core.model.ListeningResult
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.UserMistake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ReportBuilderTest {
    private val z = ZoneOffset.UTC
    private fun ms(day: Long) = LocalDate.ofEpochDay(day).atStartOfDay(z).toInstant().toEpochMilli() + 3_600_000

    @Test fun `period totals and comparison with previous period`() {
        val (from, to) = ReportBuilder.monthBounds(2026, 11)
        val prevDay = from - 3
        val activity = listOf(
            DailyActivity(from, 1_800, 1, 10, 600), DailyActivity(from + 1, 1_200, 0, 5, 0), DailyActivity(from + 2, 0, 0, 0, 0),
            DailyActivity(prevDay, 600, 1, 0, 0), DailyActivity(to + 1, 9_999, 9, 9, 9),
        )
        val r = ReportBuilder.build(from, to, activity,
            listening = listOf(ListeningResult("a", CefrLevel.B1, 1f, ms(from)), ListeningResult("b", CefrLevel.B1, 0.5f, ms(from + 3)), ListeningResult("c", CefrLevel.A2, 0.5f, ms(prevDay))),
            pronunciation = emptyList(),
            conversations = listOf(ConversationScore(ms(from + 1), 3.5f)),
            quizzes = emptyList(),
            mistakes = listOf(UserMistake(1, MistakeCategory.PREPOSITION, "depend of", "depend on", "x", null, null, 4, ms(from + 2))),
            zone = z)
        assertEquals(3_000, r.totalSeconds); assertEquals(600, r.previousTotalSeconds)
        assertEquals(2, r.daysPracticed); assertEquals(1, r.lessonsCompleted); assertEquals(15, r.wordsReviewed)
        assertEquals(0.75f, r.listeningAverage!!, 0.001f); assertEquals(0.5f, r.previousListeningAverage!!, 0.001f)
        assertEquals(3.5f, r.conversationScore!!, 0.001f); assertNull(r.pronunciationAverage)
        assertEquals("depend of", r.topMistakes.single().original)
        val text = ReportBuilder.toText("Rapport mensuel", r)
        assertTrue(text.contains("du 1 novembre 2026 au 30 novembre 2026".replaceFirstChar { it.uppercase() }))
        assertTrue(text.contains("75 % de bonnes réponses (en hausse"))
        assertTrue(text.contains("50 min (en hausse"))
    }

    @Test fun `bounds and trends`() {
        assertEquals(LocalDate.of(2026, 11, 30).toEpochDay(), ReportBuilder.weekBounds(LocalDate.of(2026, 12, 3).toEpochDay()).first) // lundi
        assertEquals("nouveau", ReportBuilder.trend(3f, null))
        assertEquals("stable", ReportBuilder.trend(3f, 3f))
        assertEquals("—", ReportBuilder.trend(null, 2f))
        assertTrue(ReportBuilder.trend(2f, 3f).startsWith("en baisse"))
    }
}
