package com.englishcoachai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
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
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // L'écran de démarrage reste affiché le temps de lire les préférences : on sait alors
        // s'il faut ouvrir l'accueil (premier lancement) ou le tableau de bord.
        val loaded = MutableStateFlow<UserPreferences?>(null)
        lifecycleScope.launch { preferences.preferences.collect { loaded.value = it } }
        splash.setKeepOnScreenCondition { loaded.value == null }
        setContent {
            val prefs by loaded.collectAsStateWithLifecycle()
            prefs?.let { p ->
                val startWithOnboarding = remember { !p.onboardingCompleted }
                EnglishCoachTheme(p.themeMode) { EnglishCoachApp(startWithOnboarding = startWithOnboarding) }
            }
        }
    }
}
