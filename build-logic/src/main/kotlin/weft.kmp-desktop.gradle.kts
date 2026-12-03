@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    // The Web target publishes `wasm-js` artifacts for browser consumers. A browser test
    // environment is left out on purpose: it makes the Kotlin plugin inject its Node.js and Yarn
    // repositories into the root project, and this build resolves everything from the settings
    // repositories (FAIL_ON_PROJECT_REPOS). Phase 1 verifies Web support by compiling the target
    // and checking its publication metadata.
    wasmJs()
}
