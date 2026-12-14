// swift-tools-version: 5.9
import PackageDescription

// The Weft repository is also the versioned SwiftPM source for the Swift wrappers that our Kotlin
// Apple targets import through `swiftPMDependencies`. This root manifest is a thin catalog: each
// module keeps its own package manifest next to its sources for local development, and the catalog
// only points at those sources so a published KMP artifact can depend on
// `https://github.com/run-spot/Weft.git` at its own release tag instead of a local build-machine
// path. Add one product/target pair here per module that ships a Swift wrapper.
let package = Package(
    name: "Weft",
    // macOS 13.1 is the floor `RiveRuntime` declares, and the WeftRiveKit tests build on a macOS
    // host; every other product keeps its own lower floor.
    platforms: [.iOS("16.1"), .macOS("13.1")],
    products: [
        .library(name: "WeftLiveKit", targets: ["WeftLiveKit"]),
        .library(name: "WeftBillingKit", targets: ["WeftBillingKit"]),
        .library(name: "WeftBiometricsKit", targets: ["WeftBiometricsKit"]),
        .library(name: "WeftGlassKit", targets: ["WeftGlassKit"]),
        .library(name: "WeftRiveKit", targets: ["WeftRiveKit"]),
    ],
    dependencies: [
        // `weft-rive`'s façade imports the vendor package directly, so the Kotlin module names one
        // Swift package and the runtime stays invisible to the KMP publication.
        .package(url: "https://github.com/rive-app/rive-ios", exact: "6.32.0"),
    ],
    targets: [
        .target(
            name: "WeftLiveKit",
            path: "weft-live/iosInterop/WeftLiveKit/Sources/WeftLiveKit"
        ),
        .testTarget(
            name: "WeftLiveKitTests",
            dependencies: ["WeftLiveKit"],
            path: "weft-live/iosInterop/WeftLiveKit/Tests/WeftLiveKitTests"
        ),
        .target(
            name: "WeftBillingKit",
            path: "weft-billing/iosInterop/WeftBillingKit/Sources/WeftBillingKit"
        ),
        .testTarget(
            name: "WeftBillingKitTests",
            dependencies: ["WeftBillingKit"],
            path: "weft-billing/iosInterop/WeftBillingKit/Tests/WeftBillingKitTests"
        ),
        .target(
            name: "WeftBiometricsKit",
            path: "weft-biometrics/iosInterop/WeftBiometricsKit/Sources/WeftBiometricsKit"
        ),
        .testTarget(
            name: "WeftBiometricsKitTests",
            dependencies: ["WeftBiometricsKit"],
            path: "weft-biometrics/iosInterop/WeftBiometricsKit/Tests/WeftBiometricsKitTests"
        ),
        .target(
            name: "WeftGlassKit",
            path: "weft-designsystem/montage/iosInterop/WeftGlassKit/Sources/WeftGlassKit"
        ),
        .testTarget(
            name: "WeftGlassKitTests",
            dependencies: ["WeftGlassKit"],
            path: "weft-designsystem/montage/iosInterop/WeftGlassKit/Tests/WeftGlassKitTests"
        ),
        .target(
            name: "WeftRiveKit",
            dependencies: [.product(name: "RiveRuntime", package: "rive-ios")],
            path: "weft-rive/iosInterop/WeftRiveKit/Sources/WeftRiveKit"
        ),
        .testTarget(
            name: "WeftRiveKitTests",
            dependencies: ["WeftRiveKit"],
            path: "weft-rive/iosInterop/WeftRiveKit/Tests/WeftRiveKitTests"
        ),
    ]
)
