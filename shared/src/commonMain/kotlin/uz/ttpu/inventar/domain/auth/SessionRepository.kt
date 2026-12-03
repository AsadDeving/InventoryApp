package uz.ttpu.inventar.domain.auth

import kotlinx.coroutines.flow.StateFlow
import uz.ttpu.inventar.core.AppError

sealed class SessionState {
    /** App just started; we don't know yet whether a saved session exists. */
    data object Checking : SessionState()

    /** [reason] explains an involuntary logout (session expired, device revoked); null after a normal logout. */
    data class LoggedOut(val reason: AppError? = null) : SessionState()
    data class LoggedIn(val user: User) : SessionState()
}

/** What the login screen should do next after a successful credentials step. */
sealed class LoginStep {
    data object Done : LoginStep()

    /** NFT-3.2: admin, accountant and management roles must enter a 2FA code. */
    data class NeedsTwoFactor(val challengeId: String) : LoginStep()
}

/**
 * Owns the logged-in state for the whole app (K1.3). Implemented in the data layer
 * (`SessionRepositoryImpl`); ViewModels only see this interface.
 */
interface SessionRepository {
    val state: StateFlow<SessionState>
    val requiresTotp: Boolean get() = false

    /** Call once at app start. Works offline from the cached profile (FT-9.7). */
    suspend fun restore()
    suspend fun login(username: String, password: String, totpCode: String? = null): Result<LoginStep>
    suspend fun verifyTwoFactor(challengeId: String, code: String): Result<LoginStep>
    suspend fun logout()

    /** NFT-3.6: called when the app returns to the foreground. */
    suspend fun checkInactivity()
    fun onUserActivity()
}
