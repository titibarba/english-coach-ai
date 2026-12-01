plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
}
android { namespace = "com.englishcoachai.core.datastore" }
dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    api(libs.androidx.datastore.preferences)
}
