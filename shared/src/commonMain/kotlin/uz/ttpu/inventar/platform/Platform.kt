package uz.ttpu.inventar.platform

/**
 * Facts about the device the shared code runs on.
 * Each platform supplies the `actual` (androidMain / iosMain); commonMain only sees this interface,
 * which keeps Android/iOS types out of shared code (module rule, see CLAUDE.md).
 */
interface Platform {
    val name: String
    val osVersion: String
}

expect fun currentPlatform(): Platform
