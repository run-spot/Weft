// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "WeftGlassKit",
    platforms: [.iOS("16.1"), .macOS("10.15")],
    products: [
        .library(name: "WeftGlassKit", targets: ["WeftGlassKit"]),
    ],
    targets: [
        .target(name: "WeftGlassKit", path: "Sources/WeftGlassKit"),
        .testTarget(
            name: "WeftGlassKitTests",
            dependencies: ["WeftGlassKit"],
            path: "Tests/WeftGlassKitTests"
        ),
    ],
)
