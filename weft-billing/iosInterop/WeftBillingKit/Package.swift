// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "WeftBillingKit",
    platforms: [.iOS("16.1"), .macOS("10.15")],
    products: [
        .library(name: "WeftBillingKit", targets: ["WeftBillingKit"]),
    ],
    targets: [
        .target(name: "WeftBillingKit", path: "Sources/WeftBillingKit"),
        .testTarget(
            name: "WeftBillingKitTests",
            dependencies: ["WeftBillingKit"],
            path: "Tests/WeftBillingKitTests",
        ),
    ],
)
