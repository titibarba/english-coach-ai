plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.dashboard" }
dependencies {
    implementation(project(":core:pedagogy"))
}
