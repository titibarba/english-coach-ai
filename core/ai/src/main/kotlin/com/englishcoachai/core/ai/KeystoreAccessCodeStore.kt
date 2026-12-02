package com.englishcoachai.core.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** Code d'accès chiffré (AES-GCM) par une clé matérielle de l'Android Keystore, jamais stocké en clair. */
@Singleton
class KeystoreAccessCodeStore @Inject constructor(@ApplicationContext private val context: Context) : AccessCodeStore {
    private val prefs by lazy { context.getSharedPreferences("secure_access", Context.MODE_PRIVATE) }
    @Volatile private var cache: String? = null
    @Volatile private var loaded = false

    @Synchronized
    override fun get(): String? {
        if (loaded) return cache
        cache = prefs.getString(KEY, null)?.let { stored ->
            runCatching {
                val (iv, data) = stored.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
                Cipher.getInstance(TRANSFORMATION).run { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)); String(doFinal(data)) }
            }.getOrNull()
        }
        loaded = true
        return cache
    }

    @Synchronized
    override fun set(code: String?) {
        val value = code?.trim()?.takeIf { it.isNotEmpty() }
        if (value == null) prefs.edit().remove(KEY).apply()
        else {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
            val enc = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(cipher.doFinal(value.toByteArray()), Base64.NO_WRAP)
            prefs.edit().putString(KEY, enc).apply()
        }
        cache = value; loaded = true
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }

    private companion object {
        const val KEY = "access_code"
        const val ALIAS = "english_coach_access_code"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AccessCodeModule {
    @Binds abstract fun store(impl: KeystoreAccessCodeStore): AccessCodeStore
}
