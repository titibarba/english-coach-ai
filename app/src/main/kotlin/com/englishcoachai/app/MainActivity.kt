package com.englishcoachai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishcoachai.app.navigation.EnglishCoachApp
import com.englishcoachai.core.data.PreferencesRepository
import com.englishcoachai.core.designsystem.EnglishCoachTheme
import com.englishcoachai.core.model.UserPreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var preferences: PreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by preferences.preferences.collectAsStateWithLifecycle(UserPreferences())
            EnglishCoachTheme(prefs.themeMode) { EnglishCoachApp() }
        }
    }
}
