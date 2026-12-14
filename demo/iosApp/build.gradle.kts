import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Delete
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

abstract class BuildSwiftPackageDependenciesTask @Inject constructor(
    private val execOperations: ExecOperations,
) : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val packageDirectory: DirectoryProperty

    @get:Input
    abstract val sdkPath: Property<String>

    @get:OutputDirectory
    abstract val buildDirectory: DirectoryProperty

    @TaskAction
    fun buildSwiftPackage() {
        execOperations.exec {
            commandLine(
                "swift",
                "build",
                "--quiet",
                "--package-path",
                packageDirectory.get().asFile.absolutePath,
                "--triple",
                "arm64-apple-ios-simulator",
                "--sdk",
                sdkPath.get(),
                "--build-path",
                buildDirectory.get().asFile.absolutePath,
            )
        }
    }
}

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    // Compose Multiplatform aggregates library composeResources (such as Montage's Pretendard
    // fonts and vector icons) into `iosSimulatorArm64AggregateResources` so the Xcode-less
    // simulator bundle can copy them under `compose-resources/`.
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.executable {
            baseName = "WeftDemo"
            entryPoint = "run.thespot.weft.demo.ios.main"
            // The app links weft-billing's Swift package, whose deployment target is iOS 16.1.
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.ios=16.1"
        }
    }

    sourceSets {
        iosMain.dependencies {
            implementation(project(":composeApp"))
            implementation(libs.compose.ui)
            // The app bootstrap starts the ads SDK, so the entry point names weft-ads itself.
            implementation("run.thespot.weft:weft-ads:0.11.0")
        }
    }
}

val simulatorApp = layout.buildDirectory.dir("app/iosSimulatorArm64/WeftDemo.app")
val simulatorExecutable = layout.buildDirectory.file("bin/iosSimulatorArm64/debugExecutable/WeftDemo.kexe")
val swiftPackageDirectory = rootProject.layout.dir(
    providers.provider {
        val packagesRoot = rootProject.layout.buildDirectory.dir("kotlin/swiftSyntheticPackages").get().asFile
        packagesRoot.listFiles()
            ?.asSequence()
            ?.filter { it.isDirectory && it.resolve("Package.swift").isFile }
            ?.firstOrNull { packageRoot ->
                packageRoot.walkTopDown()
                    .filter { it.name == "Package.swift" }
                    .any { it.readText().contains("KakaoMapsSDK-SPM") }
            }
            ?: error("Could not find the generated SwiftPM package containing KakaoMapsSDK-SPM.")
    },
)
// `swift build --build-path` writes one directory per triple, so the products of the iOS simulator
// build above land in `<build-path>/arm64-apple-ios-simulator/debug` (the target of the `debug`
// symlink beside it). The previous `out/Products/Debug-iphonesimulator` is an Xcode layout this task
// never produces, so the copy below had an empty source and silently shipped an app without the
// Kakao map framework or its `KakaoMapsSDK-SPM_KakaoMapsSDK-SPM.bundle` assets. Keep this triple in
// step with the `--triple` argument in `BuildSwiftPackageDependenciesTask`; the check below turns a
// future mismatch into a task failure instead of an incomplete app.
val swiftPackageBuildDirectory = layout.buildDirectory.dir("swiftpm/iosSimulatorArm64")
val swiftPackageProducts = swiftPackageBuildDirectory.map {
    val products = it.dir("arm64-apple-ios-simulator/debug")
    check(products.asFile.isDirectory) {
        "SwiftPM products are missing at ${products.asFile}; the app would have no Kakao map " +
            "framework or asset bundle."
    }
    products
}
val simulatorSdkPath = providers.exec {
    commandLine("xcrun", "--sdk", "iphonesimulator", "--show-sdk-path")
}.standardOutput.asText.map(String::trim)

val deleteIosSimulatorApp = tasks.register<Delete>("deleteIosSimulatorApp") {
    delete(simulatorApp)
}

val buildSwiftPackageDependencies = tasks.register<BuildSwiftPackageDependenciesTask>("buildSwiftPackageDependencies") {
    group = "distribution"
    description = "Builds SwiftPM products imported by the Kotlin/Native iOS app."
    dependsOn("linkDebugExecutableIosSimulatorArm64")
    packageDirectory.set(swiftPackageDirectory)
    sdkPath.set(simulatorSdkPath)
    buildDirectory.set(swiftPackageBuildDirectory)
}

val syncIosSimulatorApp = tasks.register<Sync>("syncIosSimulatorApp") {
    group = "distribution"
    description = "Assembles the Kotlin/Native iOS simulator app bundle."
    dependsOn(deleteIosSimulatorApp)
    dependsOn("linkDebugExecutableIosSimulatorArm64")
    dependsOn(buildSwiftPackageDependencies)
    dependsOn("iosSimulatorArm64AggregateResources")

    from(simulatorExecutable) {
        rename { "WeftDemo" }
        filePermissions {
            unix("rwxr-xr-x")
        }
    }
    from("src/Info.plist")
    // Xcode builds populate `<App>.app/compose-resources/` via `syncComposeResourcesForIos`.
    // Because this module assembles the simulator `.app` directly from a Kotlin/Native executable,
    // copy the aggregated Compose Resources here so Montage fonts and icons load at runtime.
    from(tasks.named("iosSimulatorArm64AggregateResources")) {
        into("compose-resources")
    }
    from(swiftPackageProducts) {
        include("*.bundle/**", "Assets.car")
    }
    from(swiftPackageProducts) {
        include("*.framework/**")
        exclude("**/_CodeSignature/**")
        into("Frameworks")
    }
    into(simulatorApp)
}

val signIosSimulatorApp = tasks.register<Exec>("signIosSimulatorApp") {
    group = "distribution"
    description = "Ad hoc signs the simulator app bundle for installation."
    dependsOn(syncIosSimulatorApp)
    commandLine(
        "codesign",
        "--force",
        "--deep",
        "--sign",
        "-",
        "--timestamp=none",
        simulatorApp.get().asFile.absolutePath,
    )
}

tasks.register("packageIosSimulatorApp") {
    group = "distribution"
    description = "Packages the Kotlin/Native iOS simulator app without an Xcode project."
    dependsOn(signIosSimulatorApp)
}
