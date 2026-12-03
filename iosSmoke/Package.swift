// swift-tools-version: 5.9
// K1.1 smoke test package: verifies Shared.xcframework links and runs on an iOS Simulator.

import PackageDescription

let package = Package(
    name: "IosSmoke",
    platforms: [
        .iOS(.v15),
    ],
    targets: [
        .binaryTarget(
            name: "Shared",
            path: "../shared/build/XCFrameworks/release/Shared.xcframework"
        ),
        .testTarget(
            name: "IosSmokeTests",
            dependencies: ["Shared"],
            linkerSettings: [
                .linkedLibrary("sqlite3"),
            ]
        ),
    ]
)
