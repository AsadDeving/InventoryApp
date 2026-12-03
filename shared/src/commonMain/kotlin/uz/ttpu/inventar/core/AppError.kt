package uz.ttpu.inventar.core

/**
 * Every failure the UI can show. Screens never see HTTP codes or exceptions, only these.
 * A sealed class (not interface) so SKIE turns it into a Swift enum for the iOS developer.
 * Translated text lives in [uz.ttpu.inventar.core.i18n.message].
 */
sealed class AppError {
    /** No network / DNS / socket failure. Offline-capable flows queue instead (FT-14.5). */
    data object NoConnection : AppError()
    data object Timeout : AppError()

    /** Wrong username or password. */
    data object InvalidCredentials : AppError()
    data object InvalidSignIn : AppError()

    /** NFT-3.4: account locked after 5 failed attempts. */
    data object AccountLocked : AppError()

    /** NFT-3.2: wrong or expired 2FA code. */
    data object TwoFactorInvalid : AppError()

    /** Refresh token rejected: user must log in again. */
    data object SessionExpired : AppError()

    /** NFT-3.8: an administrator revoked this phone; local data must be wiped. */
    data object DeviceRevoked : AppError()

    /** NFT-3.1 / FT-8.7: the role does not allow this action. */
    data object Forbidden : AppError()
    data object NotFound : AppError()

    /** Someone else changed the same record (e.g. two members scanned one item, FT-9.7). */
    data object Conflict : AppError()

    /** Server rejected the input; [detail] is the server's (already localized) explanation if any. */
    data class Validation(val detail: String?) : AppError()
    data class Server(val status: Int) : AppError()
    data class Unknown(val message: String?) : AppError()
}

/** Carries an [AppError] through code that can only throw (Ktor pipelines). */
class AppException(val error: AppError) : Exception(error.toString())

/** The [AppError] inside a failed [Result]. Data-layer calls always fail with [AppException]. */
fun Throwable.asAppError(): AppError = (this as? AppException)?.error ?: AppError.Unknown(message)
