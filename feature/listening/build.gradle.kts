plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.listening" }
dependencies { implementation(project(":core:pedagogy")) }
