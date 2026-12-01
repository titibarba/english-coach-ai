import org.gradle.api.Plugin
import org.gradle.api.Project

/** Module de fonctionnalité : UI Compose + ViewModel Hilt + routes de navigation typées. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("englishcoach.android.library")
        pluginManager.apply("englishcoach.android.compose")
        pluginManager.apply("englishcoach.hilt")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        dependencies.apply {
            add("implementation", project(":core:model"))
            add("implementation", project(":core:designsystem"))
            add("implementation", project(":core:data"))
            add("implementation", libs.lib("androidx-hilt-navigation-compose"))
            add("implementation", libs.lib("androidx-navigation-compose"))
            add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
            add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
            add("implementation", libs.lib("kotlinx-serialization-json"))
        }
        Unit
    }
}
