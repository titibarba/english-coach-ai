plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
}
android { namespace = "com.englishcoachai.core.notifications" }
dependencies {
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    api(libs.androidx.work.runtime.ktx)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
}
