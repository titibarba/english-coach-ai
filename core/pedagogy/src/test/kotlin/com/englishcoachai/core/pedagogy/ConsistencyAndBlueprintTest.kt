package com.englishcoachai.core.pedagogy

import org.junit.Assert.assertEquals
import org.junit.Test

class ConsistencyAndBlueprintTest {
    @Test fun `streak survives until today is over`() {
        val c = ConsistencyCalculator.compute(setOf(97L, 98L, 99L), todayEpochDay = 100L)
        assertEquals(3, c.currentStreak)
    }

    @Test fun `missed day resets current streak but keeps longest`() {
        val c = ConsistencyCalculator.compute(setOf(90L, 91L, 92L, 93L, 99L, 100L), todayEpochDay = 100L)
        assertEquals(2, c.currentStreak)
        assertEquals(4, c.longestStreak)
        assertEquals(2, c.daysPracticedLast7)
        assertEquals(6, c.daysPracticedLast30)
    }

    @Test fun `empty history`() {
        assertEquals(Consistency(0, 0, 0, 0), ConsistencyCalculator.compute(emptySet(), 10L))
    }

    @Test fun `blueprint has twelve consecutive weeks`() {
        assertEquals((1..12).toList(), ProgramBlueprint.weeks.map { it.week })
    }
}
