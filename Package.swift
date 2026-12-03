// swift-tools-version: 5.9
// Raqamli Inventar — Shared KMP XCFramework Swift Package template (K1.1).
//
// Consumption options for the iOS developer (see docs/ios/BUILD.md):
// 1. Remote release binary (default below): replace <VERSION> and <CHECKSUM> with the values
//    published by the GitHub Actions release on tag `ios-v<VERSION>`.
// 2. Local macOS build: comment out the remote `url`/`checksum` target and uncomment `path`.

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
            url: "https://github.com/OWNER/REPO/releases/download/ios-v0.1.0/Shared.xcframework.zip",
            checksum: "REPLACE_WITH_SWIFT_PACKAGE_COMPUTE_CHECKSUM_OUTPUT"
        ),
        // Local development alternative (after `./gradlew :shared:assembleSharedXCFramework` on macOS):
        // .binaryTarget(
        //     name: "Shared",
        //     path: "shared/build/XCFrameworks/release/Shared.xcframework"
        // ),
    ]
)
