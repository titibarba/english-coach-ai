plugins { alias(libs.plugins.ec.android.feature) }
android { namespace = "com.englishcoachai.feature.vocabulary" }
dependencies { implementation(project(":core:pedagogy")) }
