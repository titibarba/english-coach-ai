package com.englishcoachai.core.speech

import com.englishcoachai.core.pedagogy.pronunciation.AudioStats
import kotlinx.coroutines.flow.Flow
import java.io.File

enum class SpeechError(val messageFr: String) {
    PERMISSION("Autorisez l'accès au micro dans les paramètres d'Android."),
    NO_SPEECH("Aucune parole détectée. Parlez un peu plus fort, près du téléphone."),
    NO_MATCH("Le moteur n'a pas reconnu de mots. Réessayez plus lentement."),
    NOT_AVAILABLE("Aucun service de reconnaissance vocale anglaise sur cet appareil (installez Google ou une voix anglaise)."),
    NETWORK("Reconnaissance indisponible sans connexion pour cette langue sur cet appareil."),
    BUSY("Le micro ou le service vocal est déjà utilisé. Réessayez dans un instant."),
    OTHER("La reconnaissance vocale a échoué. Réessayez."),
}

sealed interface SpeechEvent {
    /** Niveau sonore normalisé (0 à 1) pendant l'écoute. */
    data class Level(val value: Float) : SpeechEvent
    data class Partial(val text: String) : SpeechEvent
    data object Processing : SpeechEvent
    /**
     * [hypotheses] : transcriptions proposées par le moteur, la plus probable d'abord.
     * [audioFile] : enregistrement WAV pour la réécoute (null en reconnaissance directe).
     * [stats] : mesures de fluidité sur l'enregistrement (null si pas d'enregistrement).
     */
    data class Result(val hypotheses: List<String>, val confidence: Float?, val audioFile: File?, val stats: AudioStats?) : SpeechEvent
    data class Error(val error: SpeechError, val audioFile: File? = null, val stats: AudioStats? = null) : SpeechEvent
}

/** Accès au micro et à la reconnaissance vocale (anglais nord-américain). */
interface SpeechEngine {
    /** Vrai si la réécoute est possible (enregistrement puis reconnaissance à partir du fichier). */
    val supportsRecording: Boolean
    fun isRecognitionAvailable(): Boolean

    /** Lecture d'une phrase cible : enregistrement (si possible) puis reconnaissance. S'arrête seul après un silence. */
    fun recordAndRecognize(outFile: File): Flow<SpeechEvent>

    /** Dictée en direct pour la conversation vocale ; aucun audio n'est conservé. */
    fun dictate(): Flow<SpeechEvent>

    /** Termine l'écoute en cours (le résultat est ensuite émis). */
    fun stop()
}
