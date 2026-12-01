package com.englishcoachai.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.englishcoachai.core.data.ContentSeeder
import com.englishcoachai.core.data.UserRepository
import dagger.hilt.android.testing.HiltAndroidRule
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import javax.inject.Inject

abstract class AppTestBase {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var seeder: ContentSeeder
    @Inject lateinit var users: UserRepository

    @Before fun seed() {
        hilt.inject()
        runBlocking { users.ensureProfileId(); seeder.seedIfNeeded() }
        compose.waitForIdle()
    }
}
