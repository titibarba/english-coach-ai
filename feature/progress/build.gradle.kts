plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.progress" }
dependencies {
    implementation(project(":core:pedagogy"))
}
