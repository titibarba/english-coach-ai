package com.englishcoachai.core.database.di

import android.content.Context
import androidx.room.Room
import com.englishcoachai.core.database.DatabaseKeyManager
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.database.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): EnglishCoachDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = DatabaseKeyManager(context).getOrCreatePassphrase()
        return Room.databaseBuilder(context, EnglishCoachDatabase::class.java, EnglishCoachDatabase.NAME)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .addMigrations(*Migrations.ALL)
            .build()
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DaoModule {
    @Provides fun userDao(db: EnglishCoachDatabase) = db.userDao()
    @Provides fun vocabularyDao(db: EnglishCoachDatabase) = db.vocabularyDao()
    @Provides fun contentDao(db: EnglishCoachDatabase) = db.contentDao()
    @Provides fun activityDao(db: EnglishCoachDatabase) = db.activityDao()
}
