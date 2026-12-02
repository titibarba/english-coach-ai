pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
    }
}
rootProject.name = "EnglishCoachAI"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")
include(":backend")
include(":core:model", ":core:common", ":core:pedagogy", ":core:evaluation")
include(":core:designsystem", ":core:database", ":core:datastore", ":core:data", ":core:ai", ":core:notifications", ":core:speech")
include(
    ":feature:dashboard", ":feature:program", ":feature:lesson", ":feature:tutor",
    ":feature:pronunciation", ":feature:listening", ":feature:grammar", ":feature:vocabulary",
    ":feature:finance", ":feature:simulation", ":feature:history", ":feature:progress", ":feature:settings",
    ":feature:onboarding", ":feature:assessment",
)
