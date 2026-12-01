package com.englishcoachai.core.pedagogy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2SchedulerTest {
    private val now = 1_000_000L
    private val day = 86_400_000L

    @Test fun `first successful review schedules next day`() {
        val r = Sm2Scheduler.review(SrsState(), 4, now)
        assertEquals(1, r.state.intervalDays)
        assertEquals(1, r.state.repetitions)
        assertEquals(now + day, r.nextReviewAtMillis)
    }

    @Test fun `second successful review schedules six days`() {
        val r = Sm2Scheduler.review(SrsState(2.5, 1, 1), 4, now)
        assertEquals(6, r.state.intervalDays)
    }

    @Test fun `third review multiplies interval by ease`() {
        val r = Sm2Scheduler.review(SrsState(2.5, 6, 2), 5, now)
        assertEquals(15, r.state.intervalDays)
        assertEquals(2.6, r.state.easeFactor, 1e-9)
    }

    @Test fun `failure resets repetitions and lowers ease`() {
        val r = Sm2Scheduler.review(SrsState(2.5, 15, 3), 1, now)
        assertEquals(0, r.state.repetitions)
        assertEquals(1, r.state.intervalDays)
        assertTrue(r.state.easeFactor < 2.5)
    }

    @Test fun `ease never drops below minimum`() {
        var s = SrsState()
        repeat(20) { s = Sm2Scheduler.review(s, 0, now).state }
        assertEquals(SrsState.MIN_EASE, s.easeFactor, 1e-9)
    }

    @Test fun `difficult words come back sooner than easy words`() {
        var hard = SrsState(); var easy = SrsState()
        repeat(4) {
            hard = Sm2Scheduler.review(hard, 3, now).state
            easy = Sm2Scheduler.review(easy, 5, now).state
        }
        assertTrue(hard.intervalDays < easy.intervalDays)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid quality is rejected`() { Sm2Scheduler.review(SrsState(), 6, now) }
}
