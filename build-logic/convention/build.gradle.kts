plugins { `kotlin-dsl` }

group = "com.englishcoachai.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.ksp.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") { id = "englishcoach.android.application"; implementationClass = "AndroidApplicationConventionPlugin" }
        register("androidLibrary") { id = "englishcoach.android.library"; implementationClass = "AndroidLibraryConventionPlugin" }
        register("androidCompose") { id = "englishcoach.android.compose"; implementationClass = "AndroidComposeConventionPlugin" }
        register("androidFeature") { id = "englishcoach.android.feature"; implementationClass = "AndroidFeatureConventionPlugin" }
        register("hilt") { id = "englishcoach.hilt"; implementationClass = "HiltConventionPlugin" }
        register("jvmLibrary") { id = "englishcoach.jvm.library"; implementationClass = "JvmLibraryConventionPlugin" }
    }
}
