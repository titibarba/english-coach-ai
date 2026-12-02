package com.englishcoachai.app

import com.englishcoachai.core.ai.AccessCodeModule
import com.englishcoachai.core.ai.AccessCodeStore
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/** Robolectric n'a pas d'Android Keystore : stockage en mémoire pour les tests. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [AccessCodeModule::class])
object TestAccessCodeModule {
    @Provides @Singleton
    fun store(): AccessCodeStore = object : AccessCodeStore {
        private var code: String? = null
        override fun get() = code
        override fun set(code: String?) { this.code = code }
    }
}
