package com.englishcoachai.app

import android.app.Activity
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import com.englishcoachai.core.data.ContentSeeder
import com.englishcoachai.core.data.UserRepository
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import dagger.hilt.android.testing.HiltAndroidRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import javax.inject.Inject

/** Lance l'activité après la préparation des données (contenu chargé, accueil terminé ou non). */
abstract class AppTestBase {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    @Inject lateinit var seeder: ContentSeeder
    @Inject lateinit var users: UserRepository
    @Inject lateinit var prefs: UserPreferencesDataSource

    protected open val onboardingCompleted = true
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun launch() {
        hilt.inject()
        runBlocking {
            users.ensureProfileId()
            seeder.seedIfNeeded()
            prefs.setOnboardingCompleted(onboardingCompleted)
        }
        beforeLaunch()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    /** Préparation propre à un test, avant l'ouverture de l'activité. */
    protected open fun beforeLaunch() {}

    @After fun close() { scenario?.close() }

    protected fun shot(name: String) {
        compose.waitForIdle()
        val dir = java.io.File("build/screenshots").apply { mkdirs() }
        java.io.File(dir, "$name.png").outputStream().use {
            val view = activity().window.decorView
            val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bmp))
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    protected fun activity(): Activity {
        var a: Activity? = null
        scenario!!.onActivity { a = it }
        return a!!
    }
}
