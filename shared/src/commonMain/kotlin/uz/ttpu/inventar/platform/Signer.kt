package uz.ttpu.inventar.platform

/**
 * K5.1 (FT-5.3, FT-9.13): hands a signing challenge to an external digital-signature app
 * (e.g. E-IMZO Mobile) on the phone.
 *
 * Kept intentionally generic in KMP: shared `SigningFlow` fetches a challenge URL from the
 * backend, invokes [open], and polls the backend for the signed result. How E-IMZO is invoked
 * on iOS (custom URL scheme / Universal Link / SDK) is an iOS-side decision.
 *
 * **Async model:**
 * - Both [isAvailable] and [open] are synchronous (not `suspend`, not `Flow`). The asynchronous
 *   polling for signature completion lives in shared `SigningFlow.sign(...)`.
 *
 * **Threading:**
 * - Called from `viewModelScope` (typically main thread). On iOS, `UIApplication.shared.canOpenURL`
 *   and `UIApplication.shared.open(_:)` must execute on the main thread (`@MainActor` /
 *   `DispatchQueue.main`).
 *
 * **Errors:**
 * - Neither method throws. [isAvailable] returns `false` if no handler app is installed or the
 *   URL scheme is not whitelisted in `Info.plist` (`LSApplicationQueriesSchemes`).
 * - [open] returns `false` if the URL is malformed or the OS refuses to launch the handler app;
 *   shared `SigningFlow` maps `false` to `SignOutcome.AppMissing`.
 *
 * **Cancellation:**
 * - [open] itself is fire-and-forget once handed to the OS. Cancelling the enclosing
 *   `SigningFlow.sign(...)` coroutine stops backend polling cleanly.
 */
interface Signer {
    /** Returns `true` if an app capable of handling signing links (e.g. E-IMZO Mobile) is installed. */
    fun isAvailable(): Boolean

    /**
     * Launches the external signer with [deepLink].
     * @return `true` if the OS accepted the launch request, `false` if nothing could open it.
     */
    fun open(deepLink: String): Boolean
}

/** Default when the platform supplies none (tests, or a build without E-IMZO support). */
object NoSigner : Signer {
    override fun isAvailable() = false
    override fun open(deepLink: String) = false
}
