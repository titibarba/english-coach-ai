plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.lesson" }
dependencies {
    implementation(project(":core:pedagogy"))
}
