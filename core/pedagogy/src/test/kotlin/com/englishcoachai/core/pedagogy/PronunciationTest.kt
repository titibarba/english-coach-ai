package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.pedagogy.pronunciation.AudioAnalyzer
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationAnalyzer
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationBank
import com.englishcoachai.core.pedagogy.pronunciation.WavWriter
import com.englishcoachai.core.pedagogy.pronunciation.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PronunciationTest {
    private val rate = 16_000

    /** Signal synthétique : alternance de « parole » (sinusoïde) et de silence (bruit faible). */
    private fun signal(vararg segments: Pair<Boolean, Int>): ShortArray {
        val out = ArrayList<Short>()
        for ((voiced, ms) in segments) repeat(rate * ms / 1000) { i ->
            out += if (voiced) (8_000 * sin(2 * PI * 220 * i / rate)).toInt().toShort() else ((i % 7) - 3).toShort()
        }
        return out.toShortArray()
    }

    @Test fun `perfect reading matches every word`() {
        val r = PronunciationAnalyzer.analyze("Your renewal rate is really competitive.", listOf("your renewal rate is really competitive"))
        assertEquals(1f, r.matchRatio, 0.001f)
        assertTrue(r.missedWords.isEmpty())
    }

    @Test fun `missed and substituted words are identified and the best hypothesis is used`() {
        val r = PronunciationAnalyzer.analyze(
            "I think the third payment is due this month.",
            listOf("I sink the turd payment is due dis month", "I think the third payment is do this month"),
        )
        assertEquals("i think the third payment is do this month", r.transcript.lowercase())
        assertEquals(listOf("due"), r.missedWords)
        assertEquals(WordStatus.SUBSTITUTED, r.words.first { it.target == "due" }.status)
        assertEquals("do", r.words.first { it.target == "due" }.heard)
        assertEquals(8 / 9f, r.matchRatio, 0.001f)
    }

    @Test fun `omissions extra words and th tips`() {
        val r = PronunciationAnalyzer.analyze("Thank you for thinking of me.", listOf("sank you for sinking of me today"))
        assertEquals(listOf("Thank", "thinking"), r.missedWords)
        assertEquals(listOf("today"), r.extraWords)
        assertTrue(r.tips.first().contains("th"))
        val none = PronunciationAnalyzer.analyze("How is your house?", emptyList())
        assertEquals(0f, none.matchRatio, 0.0f)
        assertEquals(4, none.missedWords.size)
    }

    @Test fun `numbers and punctuation are normalised`() {
        val r = PronunciationAnalyzer.analyze("Your monthly payment is three thousand dollars.", listOf("Your monthly payment is 3 thousand dollars"))
        assertEquals(1f, r.matchRatio, 0.001f)
        assertEquals(listOf("i'd", "like", "to"), PronunciationAnalyzer.tokens("I’d like to…"))
    }

    @Test fun `audio analysis measures speaking time and pauses`() {
        val s = signal(false to 600, true to 800, false to 500, true to 700, false to 200, true to 300, false to 900)
        val stats = AudioAnalyzer.analyze(s, rate)
        assertTrue(stats.hasSpeech)
        assertEquals(1, stats.pauseCount) // 500 ms compte, 200 ms non
        assertEquals(2_500.0, stats.speakingMs.toDouble(), 60.0) // 800 + 500 + 700 + 200 + 300
        assertEquals(4_000.0, stats.durationMs.toDouble(), 1.0) // 600 + 800 + 500 + 700 + 200 + 300 + 900
        assertEquals(120f, AudioAnalyzer.wordsPerMinute(5, stats)!!, 4f)
    }

    @Test fun `silence has no speech and no fluency figures`() {
        val stats = AudioAnalyzer.analyze(signal(false to 2_000), rate)
        assertTrue(!stats.hasSpeech)
        assertNull(AudioAnalyzer.wordsPerMinute(5, stats))
        assertNull(PronunciationAnalyzer.analyze("Hello there", listOf("hello there"), stats).wordsPerMinute)
    }

    @Test fun `wav header is valid`() {
        val bytes = WavWriter.toBytes(ShortArray(16_000), rate)
        assertEquals(44 + 32_000, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4)); assertEquals("WAVE", String(bytes, 8, 4)); assertEquals("data", String(bytes, 36, 4))
        assertEquals(16_000, java.nio.ByteBuffer.wrap(bytes, 24, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int)
    }

    @Test fun `drill bank is complete`() {
        assertEquals(PronunciationBank.drills.size, PronunciationBank.drills.map { it.code }.toSet().size)
        PronunciationBank.drills.forEach { assertEquals(it.code, 3, it.sentences.size) }
    }
}
