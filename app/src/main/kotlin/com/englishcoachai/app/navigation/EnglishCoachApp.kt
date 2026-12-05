package com.englishcoachai.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.englishcoachai.core.designsystem.EcScreen
import com.englishcoachai.core.designsystem.NavCard
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.feature.dashboard.DashboardActions
import com.englishcoachai.feature.assessment.AssessmentRoute
import com.englishcoachai.feature.assessment.assessmentScreen
import com.englishcoachai.feature.onboarding.OnboardingRoute
import com.englishcoachai.feature.onboarding.onboardingScreen
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import com.englishcoachai.feature.dashboard.DashboardRoute
import com.englishcoachai.feature.dashboard.dashboardScreen
import com.englishcoachai.feature.finance.FinanceRoute
import com.englishcoachai.feature.finance.financeScreen
import com.englishcoachai.feature.grammar.GrammarRoute
import com.englishcoachai.feature.grammar.grammarScreen
import com.englishcoachai.feature.history.HistoryRoute
import com.englishcoachai.feature.history.historyScreen
import com.englishcoachai.feature.lesson.LessonRoute
import com.englishcoachai.feature.lesson.lessonScreens
import com.englishcoachai.feature.lesson.LessonRunRoute
import com.englishcoachai.feature.grammar.GrammarPracticeRoute
import com.englishcoachai.feature.listening.ListeningRoute
import com.englishcoachai.feature.listening.listeningScreens
import com.englishcoachai.feature.listening.ListeningExerciseRoute
import com.englishcoachai.feature.program.ProgramRoute
import com.englishcoachai.feature.program.programScreen
import com.englishcoachai.feature.progress.ProgressRoute
import com.englishcoachai.feature.progress.progressScreen
import com.englishcoachai.feature.progress.reportScreens
import com.englishcoachai.feature.progress.ReportRoute
import com.englishcoachai.feature.progress.WeeklyReviewRoute
import com.englishcoachai.feature.pronunciation.PronunciationRoute
import com.englishcoachai.feature.pronunciation.pronunciationScreens
import com.englishcoachai.feature.pronunciation.DrillRoute
import com.englishcoachai.feature.settings.SettingsRoute
import com.englishcoachai.feature.settings.settingsScreen
import com.englishcoachai.feature.simulation.SimulationRoute
import com.englishcoachai.feature.simulation.simulationScreen
import com.englishcoachai.feature.tutor.TutorChatRoute
import com.englishcoachai.feature.tutor.TutorRoute
import com.englishcoachai.feature.tutor.VoiceConversationRoute
import com.englishcoachai.feature.tutor.tutorScreens
import com.englishcoachai.feature.vocabulary.VocabularyReviewRoute
import com.englishcoachai.feature.vocabulary.VocabularyRoute
import com.englishcoachai.feature.vocabulary.vocabularyScreens
import com.englishcoachai.core.model.VocabularyCategory
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable data object PracticeRoute

enum class TopLevelDestination(val label: String, val selectedIcon: ImageVector, val icon: ImageVector, val route: Any, val routeClass: KClass<*>) {
    HOME("Accueil", Icons.Filled.Home, Icons.Outlined.Home, DashboardRoute, DashboardRoute::class),
    PROGRAM("Parcours", Icons.Filled.School, Icons.Outlined.School, ProgramRoute, ProgramRoute::class),
    TUTOR("Prof IA", Icons.Filled.Chat, Icons.Outlined.Chat, TutorRoute, TutorRoute::class),
    PRACTICE("Pratique", Icons.Filled.SportsGymnastics, Icons.Outlined.SportsGymnastics, PracticeRoute, PracticeRoute::class),
    PROGRESS("Progrès", Icons.Filled.Insights, Icons.Outlined.Insights, ProgressRoute, ProgressRoute::class),
}

/** Barre de navigation en bas sur téléphone, rail latéral sur tablette et écrans larges (adaptatif). */
@Composable
fun EnglishCoachApp(startWithOnboarding: Boolean = false, nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    // Pas de navigation globale pendant l'accueil et le test : l'utilisateur reste concentré.
    val immersive = destination?.let { it.hasRoute(OnboardingRoute::class) || it.hasRoute(AssessmentRoute::class) } ?: startWithOnboarding
    val defaultType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    // Grands caractères : seul l'onglet actif garde son libellé ; les autres sont décrits pour TalkBack.
    val compactLabels = LocalDensity.current.fontScale > 1.3f
    NavigationSuiteScaffold(
        layoutType = if (immersive) NavigationSuiteType.None else defaultType,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { d ->
                val selected = destination?.hierarchy?.any { it.hasRoute(d.routeClass) } == true
                item(
                    selected = selected,
                    onClick = { nav.navigateTopLevel(d) },
                    alwaysShowLabel = !compactLabels,
                    icon = { Icon(if (selected) d.selectedIcon else d.icon, contentDescription = if (compactLabels && !selected) d.label else null) },
                    label = { Text(d.label, maxLines = 1, softWrap = false, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_${d.name}"),
                )
            }
        },
    ) {
        AppNavHost(nav, startWithOnboarding)
    }
}

fun NavHostController.navigateTopLevel(d: TopLevelDestination) = navigate(d.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppNavHost(nav: NavHostController, startWithOnboarding: Boolean) {
    val back: () -> Unit = { nav.popBackStack() }
    val goHome: () -> Unit = { nav.navigate(DashboardRoute) { popUpTo(0) { inclusive = true } } }
    NavHost(nav, startDestination = if (startWithOnboarding) OnboardingRoute else DashboardRoute) {
        onboardingScreen(
            onStartTest = { nav.navigate(AssessmentRoute) { popUpTo(0) { inclusive = true } } },
            onSkipTest = goHome,
        )
        assessmentScreen(
            onExit = { if (!nav.popBackStack()) goHome() },
            onOpenProgram = { nav.navigate(ProgramRoute) { popUpTo(0) { inclusive = true } } },
        )
        dashboardScreen(
            DashboardActions(
                openLesson = { nav.navigate(LessonRoute) },
                openReview = { nav.navigate(VocabularyReviewRoute()) },
                openTutor = { nav.navigateTopLevel(TopLevelDestination.TUTOR) },
                openSimulations = { nav.navigate(SimulationRoute) },
                openFinance = { nav.navigate(FinanceRoute) },
                openSettings = { nav.navigate(SettingsRoute) },
                openProgress = { nav.navigateTopLevel(TopLevelDestination.PROGRESS) },
                openAssessment = { nav.navigate(AssessmentRoute) },
                openWeekly = { nav.navigate(WeeklyReviewRoute) },
            )
        )
        programScreen(openAssessment = { nav.navigate(AssessmentRoute) }, openLesson = { id -> nav.navigate(LessonRunRoute(id)) })
        lessonScreens(
            onBack = back,
            openRun = { id -> nav.navigate(LessonRunRoute(id)) },
            openChat = { mode, scenarioId -> nav.navigate(TutorChatRoute(mode, scenarioId = scenarioId)) },
            openAssessment = { nav.navigate(AssessmentRoute) },
        )
        tutorScreens(
            openChat = { nav.navigate(it) },
            openVoice = { nav.navigate(VoiceConversationRoute) },
            openSettings = { nav.navigate(SettingsRoute) },
            onBack = back,
        )
        composable<PracticeRoute> { PracticeHub(nav) }
        pronunciationScreens(back) { code -> nav.navigate(DrillRoute(code)) }
        listeningScreens(back, openExercise = { code ->
            nav.navigate(ListeningExerciseRoute(code)) { popUpTo<ListeningRoute>() }
        }) { nav.navigate(TutorChatRoute(TutorMode.LISTENING.name)) }
        grammarScreen(back) { topic -> nav.navigate(GrammarPracticeRoute(topic)) }
        vocabularyScreens(back, openReview = { category -> nav.navigate(VocabularyReviewRoute(category?.name)) }, openListReview = { id -> nav.navigate(VocabularyReviewRoute(listId = id)) })
        financeScreen(back, openReview = { nav.navigate(VocabularyReviewRoute(VocabularyCategory.FINANCE.name)) }, openSimulations = { nav.navigate(SimulationRoute) })
        simulationScreen(back) { s -> nav.navigate(TutorChatRoute(s.mode.name, scenarioId = s.id)) }
        historyScreen(back) { s -> nav.navigate(TutorChatRoute(s.mode.name, sessionId = s.id)) }
        progressScreen(openHistory = { nav.navigate(HistoryRoute) }, openAssessment = { nav.navigate(AssessmentRoute) },
            openWeekly = { nav.navigate(WeeklyReviewRoute) }, openReport = { monthly -> nav.navigate(ReportRoute(monthly)) })
        reportScreens(back, openWeeklyReport = { nav.navigate(ReportRoute(false)) { popUpTo<WeeklyReviewRoute> { inclusive = true } } })
        settingsScreen(back)
    }
}

private data class PracticeEntry(val title: String, val subtitle: String, val icon: ImageVector, val route: Any)

private val practiceEntries = listOf(
    PracticeEntry("Vocabulaire", "Lexique, recherche et répétition espacée", Icons.Outlined.Translate, VocabularyRoute),
    PracticeEntry("Grammaire", "Temps verbaux, modaux, prépositions…", Icons.Outlined.Rule, GrammarRoute),
    PracticeEntry("Prononciation", "Sons difficiles pour les francophones", Icons.Outlined.RecordVoiceOver, PronunciationRoute),
    PracticeEntry("Compréhension orale", "Écoute active et questions", Icons.Outlined.Headphones, ListeningRoute),
    PracticeEntry("Finance et hypothèques", "Vocabulaire financier canadien", Icons.Outlined.AccountBalance, FinanceRoute),
    PracticeEntry("Simulations professionnelles", "Clients, renouvellements, réunions", Icons.Outlined.Work, SimulationRoute),
    PracticeEntry("Cours du jour", "Séance de 10, 15, 30 ou 45 minutes", Icons.Outlined.Style, LessonRoute),
)

@Composable
private fun PracticeHub(nav: NavHostController) {
    EcScreen("Pratique") { pad ->
        LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(practiceEntries, key = { it.title }) { e -> NavCard(e.title, e.subtitle, e.icon, { nav.navigate(e.route) }) }
        }
    }
}
