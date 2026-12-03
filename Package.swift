// swift-tools-version: 5.9
// Raqamli Inventar — Shared KMP XCFramework Swift Package (ios-v0.1.0).
//
// Consumption options for the iOS developer (see docs/ios/HANDOFF.md and docs/ios/BUILD.md):
// 1. Remote release binary (default below): add this repo URL in Xcode with Exact Version `ios-v0.1.0`.
// 2. Local macOS build: comment out the remote target and uncomment the local `path:` target.

import PackageDescription

let package = Package(
    name: "Shared",
    platforms: [
        // TZ §9.2: iOS 15 and above.
        .iOS(.v15),
    ],
    products: [
        .library(
            name: "Shared",
            targets: ["Shared"]
        ),
    ],
    targets: [
        .binaryTarget(
            name: "Shared",
            url: "https://github.com/AsadDeving/InventoryApp/releases/download/ios-v0.1.0/Shared.xcframework.zip",
            checksum: "00c642f85f01ece37d4f0606dfa0830074ec4dc972ad66935953909d101e1ea6"
        ),
        // Local development alternative (after `./gradlew :shared:assembleSharedXCFramework` on macOS):
        // .binaryTarget(
        //     name: "Shared",
        //     path: "shared/build/XCFrameworks/release/Shared.xcframework"
        // ),
    ]
)
