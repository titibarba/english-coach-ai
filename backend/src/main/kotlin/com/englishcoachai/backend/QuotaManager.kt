package com.englishcoachai.backend

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

/**
 * Limites par code d'accès, en mémoire : requêtes par minute (fenêtre glissante) et jetons par jour.
 * Protège le budget du propriétaire contre une boucle accidentelle ou un code divulgué.
 */
class QuotaManager(
    private val requestsPerMinute: Int,
    val dailyBudget: Long,
    private val clock: Clock = Clock.systemUTC(),
    private val zone: ZoneId = ZoneId.of("America/Toronto"),
) {
    private val windows = ConcurrentHashMap<String, ArrayDeque<Long>>()
    private val daily = ConcurrentHashMap<String, Pair<LocalDate, Long>>()

    fun checkAndCountRequest(caller: String) {
        val today = LocalDate.now(clock.withZone(zone))
        val used = daily[caller]?.takeIf { it.first == today }?.second ?: 0
        if (used >= dailyBudget) throw ApiException(402, "daily_quota_exceeded", "Quota quotidien atteint. Il sera renouvelé demain.")
        val now = clock.millis()
        val w = windows.computeIfAbsent(caller) { ArrayDeque() }
        synchronized(w) {
            while (w.isNotEmpty() && now - w.first() >= 60_000) w.removeFirst()
            if (w.size >= requestsPerMinute) throw ApiException(429, "rate_limited", "Trop de requêtes. Réessayez dans un instant.")
            w.addLast(now)
        }
    }

    fun recordTokens(caller: String, tokens: Long) {
        val today = LocalDate.now(clock.withZone(zone))
        daily.compute(caller) { _, prev -> if (prev == null || prev.first != today) today to tokens else today to prev.second + tokens }
    }

    fun usedToday(caller: String): Long = daily[caller]?.takeIf { it.first == LocalDate.now(clock.withZone(zone)) }?.second ?: 0
}
