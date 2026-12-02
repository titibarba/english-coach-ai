package com.englishcoachai.app

import com.englishcoachai.core.pedagogy.pronunciation.AudioAnalyzer
import com.englishcoachai.core.pedagogy.pronunciation.WavWriter
import com.englishcoachai.core.speech.SpeechEngine
import com.englishcoachai.core.speech.SpeechEvent
import com.englishcoachai.core.speech.SpeechModule
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.sin

/** Moteur vocal simulé : produit un vrai WAV (parole synthétique avec une pause) et une transcription choisie par le test. */
class FakeSpeechEngine : SpeechEngine {
    var nextHypotheses: List<String> = listOf("I sink the third payment is due this month")
    var recordCalls = 0
    var dictations = 0
    override val supportsRecording = true
    override fun isRecognitionAvailable() = true

    private fun audio(): ShortArray {
        val rate = 16_000; val out = ArrayList<Short>()
        listOf(false to 300, true to 1_500, false to 600, true to 1_500, false to 400).forEach { (voiced, ms) ->
            repeat(rate * ms / 1000) { i -> out += if (voiced) (8_000 * sin(2 * PI * 200 * i / rate)).toInt().toShort() else 0 }
        }
        return out.toShortArray()
    }

    override fun recordAndRecognize(outFile: File): Flow<SpeechEvent> = flow {
        recordCalls++
        emit(SpeechEvent.Level(0.6f))
        val samples = audio()
        outFile.parentFile?.mkdirs(); outFile.writeBytes(WavWriter.toBytes(samples, 16_000))
        emit(SpeechEvent.Processing)
        emit(SpeechEvent.Result(nextHypotheses, 0.82f, outFile, AudioAnalyzer.analyze(samples, 16_000)))
    }

    override fun dictate(): Flow<SpeechEvent> = flow {
        dictations++
        emit(SpeechEvent.Partial(nextHypotheses.first().substringBefore(' ')))
        emit(SpeechEvent.Result(nextHypotheses, 0.9f, null, null))
    }

    override fun stop() {}

    companion object { val instance = FakeSpeechEngine() }
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [SpeechModule::class])
object TestSpeechModule {
    @Provides @Singleton fun engine(): SpeechEngine = FakeSpeechEngine.instance
}
