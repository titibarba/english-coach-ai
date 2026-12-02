plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
    alias(libs.plugins.room)
}
android {
    namespace = "com.englishcoachai.core.database"
    sourceSets["test"].assets.srcDir("$projectDir/schemas")
}
room { schemaDirectory("$projectDir/schemas") }
dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    api(libs.androidx.room.runtime)
    api(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite.ktx)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
}

// Le schéma Room est exporté par KSP ; les tests de migration le lisent comme ressource de test.
tasks.matching { it.name.contains("UnitTestAssets") || it.name.contains("UnitTestResources") || it.name.startsWith("test") }.configureEach {
    if (name != "test") dependsOn(tasks.matching { it.name.startsWith("ksp") && it.name.endsWith("Kotlin") && !it.name.contains("Test") })
}
