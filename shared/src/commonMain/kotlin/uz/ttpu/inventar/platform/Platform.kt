package uz.ttpu.inventar.platform

/** Which OS the shared code runs on; sent when registering the device (NFT-3.8). */
enum class PlatformKind { ANDROID, IOS }

/**
 * Facts about the device the shared code runs on.
 * Each platform supplies the `actual` (androidMain / iosMain); commonMain only sees this interface,
 * which keeps Android/iOS types out of shared code (module rule, see CLAUDE.md).
 */
interface Platform {
    val kind: PlatformKind
    val name: String
    val osVersion: String
    val model: String
}

expect fun currentPlatform(): Platform
