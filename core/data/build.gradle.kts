plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android { namespace = "com.englishcoachai.core.data" }
dependencies {
    api(project(":core:model"))
    api(project(":core:common"))
    api(project(":core:ai"))
    implementation(project(":core:pedagogy"))
    api(project(":core:evaluation"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.okhttp.core)
    testImplementation(libs.okhttp.mockwebserver)
}
