// swift-tools-version: 5.9
import PackageDescription

// The façade `weft-rive` imports through `swiftPMDependencies`. It exists because the current
// `RiveRuntime` API (`Rive`, `RiveUIView`, `RiveController`, `ViewModelInstance`) is Swift-only: the
// ObjC headers the package still ships are the deprecated legacy data-binding surface, which cannot
// be combined with the new view. Kotlin/Native therefore cannot drive Rive on iOS directly, and the
// view, its data binding, and the property observers live here instead.
//
// `rive-ios` is reached through this manifest rather than through the Kotlin module, so the vendor
// package stays invisible to the Kotlin build and the published `swiftpm-metadata.json` names one
// package: this one.
let package = Package(
    name: "WeftRiveKit",
    platforms: [.iOS("16.1"), .macOS("13.1")],
    products: [
        .library(name: "WeftRiveKit", targets: ["WeftRiveKit"]),
    ],
    dependencies: [
        .package(url: "https://github.com/rive-app/rive-ios", exact: "6.32.0"),
    ],
    targets: [
        .target(
            name: "WeftRiveKit",
            dependencies: [.product(name: "RiveRuntime", package: "rive-ios")],
            path: "Sources/WeftRiveKit"
        ),
        .testTarget(
            name: "WeftRiveKitTests",
            dependencies: ["WeftRiveKit"],
            path: "Tests/WeftRiveKitTests"
        ),
    ]
)
