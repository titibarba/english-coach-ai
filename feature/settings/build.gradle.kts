plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.settings" }
dependencies {
    implementation(project(":core:notifications"))
    implementation(libs.androidx.activity.compose)
}
