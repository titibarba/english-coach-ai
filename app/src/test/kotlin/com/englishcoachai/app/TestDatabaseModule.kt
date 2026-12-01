package com.englishcoachai.app

import android.content.Context
import androidx.room.Room
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.database.di.DatabaseModule
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/** Robolectric ne fournit ni SQLCipher natif ni Android Keystore : base Room en mémoire pour les tests. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): EnglishCoachDatabase =
        Room.inMemoryDatabaseBuilder(context, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
}
