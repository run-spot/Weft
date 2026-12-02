plugins {
    // Applies the Kotlin serialization compiler plugin from the build-logic classpath so a module
    // that declares `@Serializable` route keys cannot load a second Kotlin Gradle plugin copy.
    id("org.jetbrains.kotlin.plugin.serialization")
}
