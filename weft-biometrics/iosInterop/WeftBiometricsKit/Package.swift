// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "WeftBiometricsKit",
    platforms: [.iOS("16.1"), .macOS("10.15")],
    products: [
        .library(name: "WeftBiometricsKit", targets: ["WeftBiometricsKit"]),
    ],
    targets: [
        .target(name: "WeftBiometricsKit", path: "Sources/WeftBiometricsKit"),
        .testTarget(
            name: "WeftBiometricsKitTests",
            dependencies: ["WeftBiometricsKit"],
            path: "Tests/WeftBiometricsKitTests"
        ),
    ],
)
