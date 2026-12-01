plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.assessment" }
dependencies { implementation(project(":core:evaluation")) }
