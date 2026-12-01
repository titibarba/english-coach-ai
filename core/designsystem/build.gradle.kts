plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.android.compose)
}
android { namespace = "com.englishcoachai.core.designsystem" }
dependencies { api(project(":core:model")) }
