pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // PREFER_SETTINGS rather than FAIL_ON_PROJECT_REPOS: the Kotlin/Wasm browser toolchain adds its
    // own Node.js, Yarn, and Binaryen download repositories to the project, which the strict mode
    // rejects ("repository ... was added by unknown code"). Declaring those three distributions here
    // keeps every module dependency coming from this block while letting the toolchain resolve.
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)

    repositories {
        google()
        mavenCentral()
        maven("https://devrepo.kakao.com/nexus/repository/kakaomap-releases/")
        // The NAVER Map SDK is not on Maven Central; the demo resolves weft-navermap from source.
        maven("https://repository.map.naver.com/archive/maven")

        // Browser toolchain downloads for the Web target. The layouts mirror the ones the Kotlin
        // plugin registers itself (node-v<v>-<classifier>.tar.gz, yarn-v<v>.tar.gz, and
        // binaryen-version_<v>-<classifier>.tar.gz).
        exclusiveContent {
            forRepository {
                ivy("https://nodejs.org/dist") {
                    name = "Node.js distributions"
                    patternLayout { artifact("v[revision]/[artifact]-v[revision]-[classifier].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("org.nodejs") }
        }
        exclusiveContent {
            forRepository {
                ivy("https://github.com/yarnpkg/yarn/releases/download") {
                    name = "Yarn distributions"
                    patternLayout { artifact("v[revision]/[artifact]-v[revision].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("com.yarnpkg") }
        }
        exclusiveContent {
            forRepository {
                ivy("https://github.com/WebAssembly/binaryen/releases/download") {
                    name = "Binaryen distributions"
                    patternLayout { artifact("version_[revision]/[artifact]-version_[revision]-[classifier].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("com.github.webassembly") }
        }
    }

    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "weft-demo"

// The demo shell and one module per capability: :demo-core holds the WeftDemoEntry contract and the
// app-level state, each :feature-* module owns its demo screen and its own Koin module, and
// :composeApp collects the registrations with getAll<WeftDemoEntry>().
include(":demo-core")
include(
    ":feature-designsystem",
    ":feature-webview",
    ":feature-map",
    ":feature-navigation",
    ":feature-sensors",
    ":feature-push",
    ":feature-platform",
    ":feature-game-bevy",
    ":feature-ads",
    ":feature-billing",
    ":feature-media",
    ":feature-biometrics",
)
include(":composeApp", ":androidApp", ":iosApp")

// Option B (measured 2026-12-09): this build consumes the released Weft libraries from Maven Central
// instead of substituting the checkout next door, so the Web deployment build uses the same artifacts
// a real consumer resolves. The version comes from weft-bom:2026.12.11 (see :demo-core).
