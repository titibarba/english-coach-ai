plugins {
    alias(libs.plugins.ec.jvm.library)
    alias(libs.plugins.kotlin.serialization)
    application
}

application { mainClass.set("com.englishcoachai.backend.MainKt") }

dependencies {
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.anthropic.java)
    implementation(libs.logback.classic)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.okhttp.mockwebserver)
}

// Image exécutable autonome : ./gradlew :backend:installDist (voir docs/BACKEND.md)
