package com.englishcoachai.core.pedagogy.pronunciation

import kotlin.math.sqrt

/** Mesures de fluidité calculées directement sur l'enregistrement (PCM 16 bits mono). */
data class AudioStats(
    val durationMs: Long,
    /** Durée entre le début et la fin de la parole (silences de début et de fin exclus). */
    val speakingMs: Long,
    /** Pauses internes de plus de [AudioAnalyzer.PAUSE_MS] ms. */
    val pauseCount: Int,
    val longestPauseMs: Long,
    val hasSpeech: Boolean,
)

object AudioAnalyzer {
    const val FRAME_MS = 20
    const val PAUSE_MS = 400L

    /**
     * Détection d'activité vocale par énergie : seuil adaptatif au bruit de fond (percentile bas),
     * suffisant pour distinguer parole et silence sans prétendre analyser les sons.
     */
    fun analyze(samples: ShortArray, sampleRate: Int): AudioStats {
        val frameSize = sampleRate * FRAME_MS / 1000
        val durationMs = samples.size * 1000L / sampleRate
        if (frameSize == 0 || samples.size < frameSize) return AudioStats(durationMs, 0, 0, 0, false)
        val rms = (0 until samples.size / frameSize).map { f ->
            var sum = 0.0
            for (i in f * frameSize until (f + 1) * frameSize) { val v = samples[i].toDouble(); sum += v * v }
            sqrt(sum / frameSize)
        }
        val sorted = rms.sorted()
        val noise = sorted[(sorted.size * 0.1).toInt().coerceAtMost(sorted.lastIndex)]
        val threshold = maxOf(noise * 3.0, MIN_SPEECH_RMS)
        val voiced = rms.map { it > threshold }
        val first = voiced.indexOfFirst { it }
        val last = voiced.indexOfLast { it }
        if (first < 0) return AudioStats(durationMs, 0, 0, 0, false)
        var pauses = 0; var longest = 0L; var run = 0
        for (i in first..last) {
            if (!voiced[i]) run++ else {
                val ms = run.toLong() * FRAME_MS
                if (ms >= PAUSE_MS) { pauses++; longest = maxOf(longest, ms) }
                run = 0
            }
        }
        return AudioStats(durationMs, (last - first + 1).toLong() * FRAME_MS, pauses, longest, true)
    }

    /** Mots par minute sur la durée de parole effective ; null si non mesurable. */
    fun wordsPerMinute(wordCount: Int, stats: AudioStats?): Float? =
        stats?.takeIf { it.hasSpeech && it.speakingMs >= 500 && wordCount > 0 }?.let { wordCount * 60_000f / it.speakingMs }

    private const val MIN_SPEECH_RMS = 300.0
}

/** Écriture d'un fichier WAV (PCM 16 bits mono) lisible par le lecteur Android pour la réécoute. */
object WavWriter {
    fun header(dataBytes: Int, sampleRate: Int): ByteArray {
        val b = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(dataBytes)
        return b.array()
    }

    fun toBytes(samples: ShortArray, sampleRate: Int): ByteArray {
        val data = java.nio.ByteBuffer.allocate(samples.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort(it) }
        return header(samples.size * 2, sampleRate) + data.array()
    }

    fun pcmBytes(samples: ShortArray): ByteArray {
        val data = java.nio.ByteBuffer.allocate(samples.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort(it) }
        return data.array()
    }
}
