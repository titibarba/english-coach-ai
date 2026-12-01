plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "com.englishcoachai.core.ai"
    buildFeatures.buildConfig = true
}
dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:datastore"))
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver)
}
