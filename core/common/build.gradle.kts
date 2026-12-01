plugins {
    alias(libs.plugins.ec.android.library)
    alias(libs.plugins.ec.hilt)
}
android { namespace = "com.englishcoachai.core.common" }
dependencies { api(libs.kotlinx.coroutines.android) }
