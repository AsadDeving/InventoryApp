package uz.ttpu.inventar.platform

/**
 * Plan K2.1 / FT-14.4: tactile and audio feedback for scan outcomes (success, warning, error).
 *
 * Extends [ScanFeedback] so any Swift or Android implementation of [Haptics] can be passed
 * directly where shared ViewModels expect [ScanFeedback].
 *
 * **Async model:**
 * - All methods ([success], [warning], [error]) are synchronous, fire-and-forget calls
 *   (not `suspend`, not `Flow`).
 *
 * **Threading:**
 * - Shared ViewModels invoke these methods from `viewModelScope` (typically main thread, or
 *   default/IO dispatcher in tests). On iOS, implementations using `UIImpactFeedbackGenerator` /
 *   `UINotificationFeedbackGenerator` must hop to `DispatchQueue.main` / `@MainActor` if called
 *   off-main.
 *
 * **Errors:**
 * - Must **never** throw. If haptics/audio hardware is unavailable, muted, or unsupported (e.g.
 *   iOS Simulator), silently no-op.
 *
 * **Cancellation:**
 * - Not cancellable; each call triggers a brief, self-terminating OS feedback event.
 */
interface Haptics : ScanFeedback {
    /** Positive feedback: accepted scan, expected item counted, gate permit allowed. */
    override fun success()

    /** Caution feedback: duplicate scan in session (FT-14.4), item from another room, unknown label. */
    override fun warning()

    /** Negative feedback: foreign QR (FT-4.2), wrong item in label verification, gate permit denied. */
    override fun error()
}
