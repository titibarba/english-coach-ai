package com.englishcoachai.core.speech

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.englishcoachai.core.pedagogy.pronunciation.AudioAnalyzer
import com.englishcoachai.core.pedagogy.pronunciation.AudioStats
import com.englishcoachai.core.pedagogy.pronunciation.WavWriter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * Implémentation Android :
 * - Android 13+ : capture PCM par [AudioRecord] (WAV conservé pour la réécoute, mesures de fluidité),
 *   puis reconnaissance à partir du fichier ([RecognizerIntent.EXTRA_AUDIO_SOURCE]).
 * - Versions antérieures : reconnaissance directe par le micro (pas de réécoute).
 * Le traitement sur l'appareil est privilégié (EXTRA_PREFER_OFFLINE).
 */
@Singleton
class AndroidSpeechEngine @Inject constructor(@ApplicationContext private val context: Context) : SpeechEngine {
    @Volatile private var stopRequested = false
    @Volatile private var activeRecognizer: SpeechRecognizer? = null

    override val supportsRecording: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    override fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    private fun hasMicPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun stop() {
        stopRequested = true
        activeRecognizer?.stopListening()
    }

    override fun recordAndRecognize(outFile: File): Flow<SpeechEvent> =
        if (!supportsRecording) dictate() else flow {
            if (!hasMicPermission()) { emit(SpeechEvent.Error(SpeechError.PERMISSION)); return@flow }
            if (!isRecognitionAvailable()) { emit(SpeechEvent.Error(SpeechError.NOT_AVAILABLE)); return@flow }
            val samples = capture { emit(SpeechEvent.Level(it)) } ?: run { emit(SpeechEvent.Error(SpeechError.BUSY)); return@flow }
            val stats = AudioAnalyzer.analyze(samples, SAMPLE_RATE)
            outFile.parentFile?.mkdirs()
            outFile.writeBytes(WavWriter.toBytes(samples, SAMPLE_RATE))
            if (!stats.hasSpeech) { emit(SpeechEvent.Error(SpeechError.NO_SPEECH, outFile, stats)); return@flow }
            emit(SpeechEvent.Processing)
            val pcm = File(context.cacheDir, "recognition.pcm").apply { writeBytes(WavWriter.pcmBytes(samples)) }
            try {
                fileRecognition(pcm).collect { e ->
                    emit(when (e) {
                        is SpeechEvent.Result -> e.copy(audioFile = outFile, stats = stats)
                        is SpeechEvent.Error -> e.copy(audioFile = outFile, stats = stats)
                        else -> e
                    })
                }
            } finally { pcm.delete() }
        }.flowOn(Dispatchers.IO)

    /** Capture jusqu'à l'arrêt manuel, 1,2 s de silence après la parole, ou 20 s. */
    @SuppressLint("MissingPermission")
    private suspend fun capture(onLevel: suspend (Float) -> Unit): ShortArray? {
        stopRequested = false
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return null
        val recorder = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 4)
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED } ?: return null
        val out = java.io.ByteArrayOutputStream()
        val frame = ShortArray(SAMPLE_RATE * FRAME_MS / 1000)
        var speechStarted = false; var silentMs = 0; var totalMs = 0
        try {
            recorder.startRecording()
            while (currentCoroutineContext().isActive && !stopRequested && totalMs < MAX_MS) {
                val n = recorder.read(frame, 0, frame.size)
                if (n <= 0) continue
                val bytes = WavWriter.pcmBytes(frame.copyOf(n)); out.write(bytes)
                var sum = 0.0; for (i in 0 until n) sum += frame[i].toDouble() * frame[i]
                val rms = sqrt(sum / n)
                onLevel((rms / 6000.0).coerceIn(0.0, 1.0).toFloat())
                totalMs += FRAME_MS
                if (rms > SPEECH_RMS) { speechStarted = true; silentMs = 0 } else if (speechStarted) silentMs += FRAME_MS
                if (speechStarted && silentMs >= END_SILENCE_MS) break
            }
        } finally {
            runCatching { recorder.stop() }; recorder.release()
        }
        val raw = out.toByteArray()
        val bb = java.nio.ByteBuffer.wrap(raw).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return ShortArray(bb.remaining()).also { bb.get(it) }
    }

    private fun baseIntent(maxResults: Int) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.CANADA.toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, maxResults)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    }

    @SuppressLint("NewApi")
    private fun fileRecognition(pcm: File): Flow<SpeechEvent> {
        val fd = ParcelFileDescriptor.open(pcm, ParcelFileDescriptor.MODE_READ_ONLY)
        val intent = baseIntent(5).apply {
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, fd)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, SAMPLE_RATE)
        }
        return recognize(intent) { runCatching { fd.close() } }
    }

    override fun dictate(): Flow<SpeechEvent> {
        if (!hasMicPermission()) return flow { emit(SpeechEvent.Error(SpeechError.PERMISSION)) }
        if (!isRecognitionAvailable()) return flow { emit(SpeechEvent.Error(SpeechError.NOT_AVAILABLE)) }
        stopRequested = false
        return recognize(baseIntent(5).apply { putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true) }) {}
    }

    private fun recognize(intent: Intent, onClose: () -> Unit): Flow<SpeechEvent> = callbackFlow {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        activeRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { trySend(SpeechEvent.Level(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { trySend(SpeechEvent.Processing) }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { trySend(SpeechEvent.Partial(it)) }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val hyps = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val conf = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()?.takeIf { it >= 0f }
                trySend(if (hyps.isEmpty()) SpeechEvent.Error(SpeechError.NO_MATCH) else SpeechEvent.Result(hyps, conf, null, null))
                close()
            }
            override fun onError(error: Int) {
                trySend(SpeechEvent.Error(mapError(error))); close()
            }
        })
        recognizer.startListening(intent)
        awaitClose {
            activeRecognizer = null
            runCatching { recognizer.destroy() }
            onClose()
        }
    }.flowOn(Dispatchers.Main)

    private fun mapError(code: Int): SpeechError = when (code) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechError.PERMISSION
        SpeechRecognizer.ERROR_NO_MATCH -> SpeechError.NO_MATCH
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechError.NO_SPEECH
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> SpeechError.NETWORK
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_AUDIO -> SpeechError.BUSY
        else -> SpeechError.OTHER
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val FRAME_MS = 20
        private const val MAX_MS = 20_000
        private const val END_SILENCE_MS = 1_200
        private const val SPEECH_RMS = 1_200.0
    }
}
