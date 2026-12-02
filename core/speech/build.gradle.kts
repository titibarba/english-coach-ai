plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
}
android { namespace = "com.englishcoachai.core.speech" }
dependencies {
    api(project(":core:pedagogy"))
    implementation(project(":core:common"))
}
