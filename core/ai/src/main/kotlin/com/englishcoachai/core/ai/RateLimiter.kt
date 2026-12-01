package com.englishcoachai.core.ai

/** Limiteur côté client (fenêtre glissante) : protège contre les envois répétés et les coûts imprévus. */
class RateLimiter(private val maxRequests: Int, private val windowMillis: Long, private val clock: () -> Long) {
    private val timestamps = ArrayDeque<Long>()

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        while (timestamps.isNotEmpty() && now - timestamps.first() >= windowMillis) timestamps.removeFirst()
        if (timestamps.size >= maxRequests) return false
        timestamps.addLast(now)
        return true
    }
}

/** Suivi local de la consommation déclarée par le backend (affiché dans les paramètres). */
class UsageTracker {
    @Volatile var inputTokens: Long = 0; private set
    @Volatile var outputTokens: Long = 0; private set
    @Volatile var requests: Int = 0; private set

    @Synchronized fun record(usage: Usage?) {
        requests++
        if (usage != null) { inputTokens += usage.inputTokens; outputTokens += usage.outputTokens }
    }
}
