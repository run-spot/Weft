plugins {
    `kotlin-dsl`
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.android.gradle.plugin)
    implementation(libs.vanniktech.gradle.publish.plugin)
    implementation(libs.kotlin.compose.compiler.plugin)
    implementation(libs.kotlin.serialization.plugin)
    implementation(libs.koin.compiler.gradle.plugin)
}
