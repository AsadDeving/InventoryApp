package uz.ttpu.inventar.network

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.network.dto.ProblemDto

/**
 * problem+json → [AppError]. The backend's stable `code` wins; the HTTP status is the fallback
 * so the app still behaves sensibly if the backend forgets a code.
 */
internal fun problemToAppError(status: Int, problem: ProblemDto?): AppError =
    when (problem?.code) {
        "INVALID_CREDENTIALS" -> AppError.InvalidCredentials
        "ACCOUNT_LOCKED" -> AppError.AccountLocked
        "TWO_FACTOR_INVALID" -> AppError.TwoFactorInvalid
        "TOKEN_EXPIRED" -> AppError.SessionExpired
        "DEVICE_REVOKED" -> AppError.DeviceRevoked
        "FORBIDDEN" -> AppError.Forbidden
        "NOT_FOUND" -> AppError.NotFound
        "VALIDATION_FAILED" -> AppError.Validation(problem.detail)
        "CONFLICT" -> AppError.Conflict
        else -> when (status) {
            400, 422 -> AppError.Validation(problem?.detail)
            401 -> AppError.SessionExpired
            403 -> AppError.Forbidden
            404 -> AppError.NotFound
            409 -> AppError.Conflict
            423 -> AppError.AccountLocked
            in 500..599 -> AppError.Server(status)
            else -> AppError.Unknown(problem?.title)
        }
    }

/** Any throwable from a network call → [AppError]. Cancellation is rethrown, never swallowed. */
fun Throwable.toAppError(): AppError = when (this) {
    is CancellationException -> throw this
    is AppException -> error
    is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException -> AppError.Timeout
    is IOException -> AppError.NoConnection
    else -> AppError.Unknown(message)
}

/** Runs one API call and returns a [Result] whose failure is always an [AppException]. */
suspend inline fun <T> apiCall(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (t: Throwable) {
        Result.failure(AppException(t.toAppError()))
    }

/** The [AppError] inside a failed [Result]. */
fun Throwable.asAppError(): AppError = (this as? AppException)?.error ?: toAppError()
