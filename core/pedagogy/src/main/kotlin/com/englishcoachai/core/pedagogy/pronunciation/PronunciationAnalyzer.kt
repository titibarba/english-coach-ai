package com.englishcoachai.core.pedagogy.pronunciation

import java.text.Normalizer

enum class WordStatus { MATCHED, SUBSTITUTED, MISSED }

data class WordResult(val target: String, val status: WordStatus, val heard: String? = null)

data class PronunciationResult(
    val words: List<WordResult>,
    /** Part des mots cibles retrouvés dans la transcription : qualité de transcription, pas un score d'accent. */
    val matchRatio: Float,
    val transcript: String,
    val extraWords: List<String>,
    val wordsPerMinute: Float?,
    val pauseCount: Int?,
    val tips: List<String>,
) {
    val missedWords: List<String> get() = words.filter { it.status != WordStatus.MATCHED }.map { it.target }
}

/**
 * Compare une phrase cible et la transcription du moteur de reconnaissance (alignement mot à mot,
 * distance d'édition). Parmi les hypothèses du moteur, retient la plus proche de la cible.
 */
object PronunciationAnalyzer {
    fun tokens(s: String): List<String> = Normalizer.normalize(s, Normalizer.Form.NFKD)
        .lowercase().replace('’', '\'')
        .replace(Regex("[^a-z0-9' ]"), " ")
        .split(' ').map { it.trim('\'') }.filter { it.isNotBlank() }
        .flatMap { NUMBER_WORDS[it]?.split(' ') ?: listOf(it) }

    fun analyze(target: String, hypotheses: List<String>, stats: AudioStats? = null): PronunciationResult {
        val targetTokens = tokens(target)
        val displayWords = target.split(Regex("\\s+")).filter { it.isNotBlank() }
        val best = hypotheses.ifEmpty { listOf("") }.map { h -> h to align(targetTokens, tokens(h)) }
            .maxBy { (_, a) -> a.count { it.first != null && it.second != null && it.first == it.second } }
        val (heardText, alignment) = best
        val results = mutableListOf<WordResult>()
        val extra = mutableListOf<String>()
        var ti = 0
        for ((t, h) in alignment) {
            when {
                t != null && h != null && t == h -> results += WordResult(display(displayWords, targetTokens, ti++, t), WordStatus.MATCHED, h)
                t != null && h != null -> results += WordResult(display(displayWords, targetTokens, ti++, t), WordStatus.SUBSTITUTED, h)
                t != null -> results += WordResult(display(displayWords, targetTokens, ti++, t), WordStatus.MISSED)
                h != null -> extra += h
            }
        }
        val matched = results.count { it.status == WordStatus.MATCHED }
        val ratio = if (targetTokens.isEmpty()) 0f else matched / targetTokens.size.toFloat()
        val missed = results.filter { it.status != WordStatus.MATCHED }.map { it.target }
        return PronunciationResult(
            words = results, matchRatio = ratio, transcript = heardText, extraWords = extra,
            wordsPerMinute = AudioAnalyzer.wordsPerMinute(tokens(heardText).size, stats),
            pauseCount = stats?.takeIf { it.hasSpeech }?.pauseCount,
            tips = tipsFor(missed),
        )
    }

    private fun display(words: List<String>, tokens: List<String>, index: Int, token: String): String =
        if (words.size == tokens.size) words[index].trim(',', '.', '?', '!', ';', ':', '"') else token

    /** Alignement de Levenshtein : paires (cible, entendu), null = insertion ou omission. */
    fun align(a: List<String>, b: List<String>): List<Pair<String?, String?>> {
        val d = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in 0..a.size) d[i][0] = i
        for (j in 0..b.size) d[0][j] = j
        for (i in 1..a.size) for (j in 1..b.size) {
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
        val out = ArrayDeque<Pair<String?, String?>>()
        var i = a.size; var j = b.size
        while (i > 0 || j > 0) {
            when {
                i > 0 && j > 0 && d[i][j] == d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1 -> { out.addFirst(a[i - 1] to b[j - 1]); i--; j-- }
                i > 0 && d[i][j] == d[i - 1][j] + 1 -> { out.addFirst(a[i - 1] to null); i-- }
                else -> { out.addFirst(null to b[j - 1]); j-- }
            }
        }
        return out.toList()
    }

    /** Conseils ciblés sur les sons difficiles pour les francophones, déduits des mots non reconnus (indicatif). */
    fun tipsFor(missed: List<String>): List<String> {
        val w = missed.map { it.lowercase() }
        val tips = mutableListOf<String>()
        if (w.any { "th" in it }) tips += "« th » : placez le bout de la langue entre les dents (think, the, monthly)."
        if (w.any { it.startsWith("h") }) tips += "« h » aspiré : soufflez légèrement au début du mot (home, how, higher)."
        if (w.any { it.endsWith("ed") }) tips += "Terminaison « -ed » : souvent /t/ ou /d/, sans prononcer le « e » (worked, approved)."
        if (w.any { it.startsWith("r") }) tips += "« r » anglais : la langue ne touche rien et recule légèrement (rate, renewal)."
        if (w.any { it.contains("ee") || it.contains("ea") }) tips += "Voyelle longue /iː/ (leave, feel) : plus longue et plus tendue que /ɪ/ (live, fill)."
        return tips.take(3)
    }

    private val NUMBER_WORDS = mapOf(
        "1" to "one", "2" to "two", "3" to "three", "4" to "four", "5" to "five", "6" to "six", "7" to "seven",
        "8" to "eight", "9" to "nine", "10" to "ten", "20" to "twenty", "30" to "thirty", "100" to "one hundred",
    )
}
