plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
}

mavenPublishing {
    coordinates(artifactId = "weft-webview")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            // `@Preview` on the shared placeholder keeps every WebView screen inspectable in the
            // Compose preview without a platform web engine.
            implementation(libs.compose.ui.tooling.preview)
        }
        androidMain.dependencies {
            // WebView lives in the Android framework; the module adds no third-party browser.
            implementation(libs.kotlinx.coroutines.android)
        }
        jvmMain.dependencies {
            // The Desktop engine hosts the operating system's own web view (WKWebView, WebView2,
            // WebKitGTK) through the Objective-C/COM/GTK C APIs, so it needs a foreign-function
            // bridge and nothing that ships a browser of its own.
            implementation(libs.jna)
        }
    }
}
