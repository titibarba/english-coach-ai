package com.englishcoachai.backend

import java.security.MessageDigest

/**
 * Codes d'accès choisis par le propriétaire du serveur (variable ACCESS_CODES, séparés par des virgules).
 * L'utilisateur saisit son code dans l'application ; il n'est jamais intégré à l'APK.
 * Comparaison en temps constant ; l'identifiant interne est une empreinte, jamais le code lui-même.
 */
class AccessControl(codes: Collection<String>) {
    private val hashes: Map<String, ByteArray> = codes.map { it.trim() }.filter { it.length >= MIN_LENGTH }
        .associate { fingerprint(it) to sha256(it) }

    init { require(hashes.isNotEmpty()) { "ACCESS_CODES doit contenir au moins un code de $MIN_LENGTH caractères ou plus" } }

    /** Retourne l'identifiant d'appelant (empreinte) si le code est valide. */
    fun authenticate(authorizationHeader: String?): String? {
        val code = authorizationHeader?.removePrefix("Bearer ")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val h = sha256(code)
        var match: String? = null
        for ((id, expected) in hashes) if (MessageDigest.isEqual(h, expected)) match = id
        return match
    }

    companion object {
        const val MIN_LENGTH = 16
        private fun sha256(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        fun fingerprint(s: String) = sha256(s).take(6).joinToString("") { "%02x".format(it) }
    }
}
