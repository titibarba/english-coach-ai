package com.englishcoachai.backend

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * Configuration par variables d'environnement (aucun secret dans le code) :
 *  ANTHROPIC_API_KEY   clé du fournisseur IA (obligatoire)
 *  ACCESS_CODES        codes d'accès des utilisateurs, séparés par des virgules (16 caractères minimum)
 *  CLAUDE_MODEL        modèle (défaut : claude-opus-5-5)
 *  RATE_PER_MINUTE     requêtes par minute et par code (défaut : 20)
 *  DAILY_TOKEN_BUDGET  jetons par jour et par code (défaut : 400000)
 *  PORT                port HTTP (défaut : 8080) ; le TLS est assuré par l'hébergeur (Cloud Run, Render, etc.)
 */
fun main() {
    val env = System.getenv()
    require(!env["ANTHROPIC_API_KEY"].isNullOrBlank()) { "ANTHROPIC_API_KEY manquante" }
    val access = AccessControl(env["ACCESS_CODES"].orEmpty().split(','))
    val quotas = QuotaManager(
        requestsPerMinute = env["RATE_PER_MINUTE"]?.toIntOrNull() ?: 20,
        dailyBudget = env["DAILY_TOKEN_BUDGET"]?.toLongOrNull() ?: 400_000,
    )
    val llm = ClaudeLlmClient.fromEnv(env["CLAUDE_MODEL"]?.takeIf { it.isNotBlank() } ?: ClaudeLlmClient.DEFAULT_MODEL)
    embeddedServer(Netty, port = env["PORT"]?.toIntOrNull() ?: 8080) { coachModule(CoachService(llm, quotas), access, quotas) }.start(wait = true)
}
