package com.englishcoachai.app

import android.app.Application
import com.englishcoachai.core.common.ApplicationScope
import com.englishcoachai.core.data.ContentSeeder
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.notifications.Notifications
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class EnglishCoachApplication : Application() {
    @Inject lateinit var seeder: ContentSeeder
    @Inject lateinit var users: UserRepository
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        appScope.launch {
            users.ensureProfileId()
            seeder.seedIfNeeded()
        }
    }
}
