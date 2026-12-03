package uz.ttpu.inventar.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uz.ttpu.inventar.domain.scan.RawScan

/**
 * Alias used by the iOS platform contract (plan K2.1).
 * Note: Kotlin typealiases are erased at the Objective-C/Swift boundary, so Swift sees [RawScan]
 * (`text: String`, `source: ScanSource`).
 */
typealias ScanEvent = RawScan

/**
 * Availability state of a platform [Scanner] (plan K2.1, FT-14.3).
 * Sealed class so SKIE generates a Swift enum (`onEnum(of:)`).
 */
sealed class ScannerStatus {
    /** Camera or external scanner is ready to emit scans. */
    data object Ready : ScannerStatus()

    /** Camera permission was denied or restricted by the user/OS. */
    data object PermissionDenied : ScannerStatus()

    /** No compatible camera or hardware scanner is available on this device. */
    data object Unavailable : ScannerStatus()
}

private val DefaultScannerStatus: StateFlow<ScannerStatus> = MutableStateFlow(ScannerStatus.Ready)

/**
 * Plan K2.1 (FT-14.3): platform scan input abstraction covering phone camera, Bluetooth HID
 * scanners, and data-collection terminals as a single stream.
 *
 * **Async model:**
 * - [scans] is a hot [Flow] of [ScanEvent] ([RawScan]). It does not complete until the app exits.
 * - [status] is a [StateFlow] reflecting current scanner availability ([ScannerStatus]).
 * - [start] and [stop] are synchronous, idempotent lifecycle hooks.
 *
 * **Threading:**
 * - Implementations may emit on any thread/dispatcher (e.g. AVFoundation metadata queue,
 *   CameraX executor, or main thread). Shared consumers collect on their own coroutine scope.
 * - [start] and [stop] are called from the UI/main thread; heavy hardware setup must be
 *   dispatched off-main inside the platform implementation.
 *
 * **Errors:**
 * - [scans] must **not** terminate with an exception on transient hardware or permission errors;
 *   report availability problems through [status] instead (e.g. [ScannerStatus.PermissionDenied]
 *   or [ScannerStatus.Unavailable]).
 *
 * **Cancellation:**
 * - Cancelling collection of [scans] or [status] stops delivery to that collector without
 *   closing the underlying hardware stream. Call [stop] when the scanning screen leaves foreground
 *   so camera/session resources are released.
 *
 * **Note on screen forwarding:**
 * - On Android, `AndroidScanner` feeds hardware/terminal scans into [scans] and only the visible
 *   screen forwards them to its ViewModel (`onScan`).
 * - On iOS, Swift can either implement [Scanner] or call `viewModel.onCameraCode(...)` /
 *   `viewModel.onScan(...)` directly from the active SwiftUI screen.
 */
interface Scanner {
    /** Hot stream of decoded QR/barcode payloads with their [uz.ttpu.inventar.domain.scan.ScanSource]. */
    val scans: Flow<ScanEvent>

    /** Current hardware/permission readiness. Defaults to [ScannerStatus.Ready] for always-on HID/terminal sinks. */
    val status: StateFlow<ScannerStatus>
        get() = DefaultScannerStatus

    /** Begins listening/capturing scans. Safe to call repeatedly (idempotent). */
    fun start() {}

    /** Pauses listening/capturing scans and releases active camera/session resources. Idempotent. */
    fun stop() {}
}

/**
 * FT-14.4: sound and vibration feedback after each scan, distinct for OK / warning / error.
 * See [Haptics] for the preferred platform interface name and full threading/error contract.
 */
interface ScanFeedback {
    /** Short confirmation beep + light haptic impact (valid scan / item matched). */
    fun success()

    /** Distinct warning tone + warning haptic (duplicate scan, unexpected room, retryable error). */
    fun warning()

    /** Error tone + error haptic (foreign QR, denied gate verdict, invalid item). */
    fun error()
}
