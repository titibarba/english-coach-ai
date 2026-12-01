plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.program" }
dependencies {
    implementation(project(":core:pedagogy"))
}
