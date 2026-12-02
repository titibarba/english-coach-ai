import java.util.Properties

plugins {
    alias(libs.plugins.ec.android.application)
    alias(libs.plugins.ec.android.compose)
    alias(libs.plugins.ec.hilt)
    alias(libs.plugins.kotlin.serialization)
}

val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

android {
    namespace = "com.englishcoachai.app"
    defaultConfig {
        applicationId = "com.englishcoachai.app"
        versionCode = 5
        versionName = "0.6.0-phase6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }
    signingConfigs {
        if (keystoreProps.isNotEmpty()) create("release") {
            storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    buildFeatures.buildConfig = true
    bundle { language { enableSplit = false } }
}

dependencies {
    listOf("model", "common", "pedagogy", "evaluation", "speech", "designsystem", "database", "datastore", "data", "ai", "notifications")
        .forEach { implementation(project(":core:$it")) }
    listOf("dashboard", "program", "lesson", "tutor", "pronunciation", "listening", "grammar", "vocabulary",
        "finance", "simulation", "history", "progress", "settings", "onboarding", "assessment").forEach { implementation(project(":feature:$it")) }

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.compose.material3.navigation.suite)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.navigation.testing)
    testImplementation(libs.okhttp.mockwebserver)
    kspTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    // Rendu natif Robolectric pour les captures d'écran des tests de tailles d'écran.
    systemProperty("robolectric.pixelCopyRenderMode", "hardware")
}
