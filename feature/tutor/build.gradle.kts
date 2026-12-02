plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.tutor" }
dependencies {
    implementation(project(":core:speech"))
    implementation(libs.androidx.activity.compose)
}
