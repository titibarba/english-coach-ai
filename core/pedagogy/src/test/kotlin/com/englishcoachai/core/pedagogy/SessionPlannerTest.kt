package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.SegmentType
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionPlannerTest {
    @Test fun `default 30 minute plan follows recommended structure`() {
        val plan = SessionPlanner.plan(30)
        assertEquals(
            listOf(SegmentType.VOCABULARY to 5, SegmentType.CONVERSATION to 10, SegmentType.GRAMMAR to 5,
                SegmentType.PROFESSIONAL to 5, SegmentType.REVIEW to 5),
            plan.segments.map { it.type to it.minutes },
        )
    }

    @Test fun `every preset sums to its duration`() {
        SessionPlanner.PRESET_DURATIONS.forEach { m -> assertEquals(m, SessionPlanner.plan(m).segments.sumOf { it.minutes }) }
    }

    @Test fun `arbitrary durations sum exactly and are clamped`() {
        (5..120).forEach { m -> assertEquals(m, SessionPlanner.plan(m).segments.sumOf { it.minutes }) }
        assertEquals(SessionPlanner.MAX_MINUTES, SessionPlanner.plan(500).totalMinutes)
        assertEquals(SessionPlanner.MIN_MINUTES, SessionPlanner.plan(1).totalMinutes)
    }

    @Test fun `every plan contains conversation and review`() {
        (5..120).forEach { m ->
            val types = SessionPlanner.plan(m).segments.map { it.type }
            assert(SegmentType.CONVERSATION in types && SegmentType.REVIEW in types) { "durée $m" }
        }
    }
}
