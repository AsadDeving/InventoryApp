package uz.ttpu.inventar.data.repository

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.domain.auth.InactivityTimer
import uz.ttpu.inventar.domain.auth.LoginStep
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AppJson
import uz.ttpu.inventar.data.remote.AuthApi
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.SessionEvents
import uz.ttpu.inventar.data.remote.TokenStore
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.data.remote.dto.BackendLoginRequestDto
import uz.ttpu.inventar.data.remote.dto.BackendUserDto
import uz.ttpu.inventar.data.remote.dto.CurrentUserDto
import uz.ttpu.inventar.data.remote.dto.DeviceRegistrationDto
import uz.ttpu.inventar.data.remote.dto.LoginResponseDto
import uz.ttpu.inventar.data.remote.dto.LoginStatusDto
import uz.ttpu.inventar.platform.Platform
import uz.ttpu.inventar.platform.SecureStore
import kotlin.uuid.Uuid

/**
 * Owns the logged-in state for the whole app (K1.3).
 *
 * - restores a saved session on start; works offline from the cached profile, because counting
 *   happens in rooms without Wi-Fi (FT-9.7)
 * - registers the phone once per install, so an admin can revoke it (NFT-3.8)
 * - logs out on refresh failure, on inactivity timeout (NFT-3.6) and on device revocation
 */
class SessionRepositoryImpl(
    private val api: AuthApi,
    private val tokens: TokenStore,
    private val secureStore: SecureStore,
    private val platform: Platform,
    private val config: ApiConfig,
    events: SessionEvents,
    private val inactivity: InactivityTimer,
    scope: CoroutineScope,
    /** K6.1: deletes the offline database (counting data, outbox). Called on device revoke and user change. */
    private val wipeLocalData: () -> Unit = {},
) : SessionRepository {
    private val _state = MutableStateFlow<SessionState>(SessionState.Checking)
    override val state: StateFlow<SessionState> = _state.asStateFlow()
    override val requiresTotp: Boolean get() = config.useBackendApi
    private val mutex = Mutex()

    init {
        scope.launch { events.expired.collect { endSession(AppError.SessionExpired) } }
    }

    /** Call once at app start. */
    override suspend fun restore() {
        if (tokens.read() == null) {
            _state.value = SessionState.LoggedOut()
            return
        }
        val cached = cachedUser()
        val restored = if (config.useBackendApi) {
            val deviceId = secureStore.get(KEY_DEVICE_ID)
            if (cached == null || deviceId == null) {
                endSession(AppError.SessionExpired)
                return
            }
            api.checkDevice(deviceId).map { cached }
        } else {
            api.me().map { it.toDomain() }
        }
        restored.fold(
            onSuccess = ::signedIn,
            onFailure = { failure ->
                when (val error = failure.asAppError()) {
                    AppError.NoConnection, AppError.Timeout ->
                        // Offline start: trust the cached profile; requests will refresh tokens later.
                        if (cached != null) signedIn(cached) else endSession(null)
                    AppError.DeviceRevoked -> endSession(error)
                    else -> endSession(if (error == AppError.SessionExpired) error else null)
                }
            },
        )
    }

    override suspend fun login(username: String, password: String, totpCode: String?): Result<LoginStep> {
        if (!config.useBackendApi) return api.login(username.trim(), password).mapCatching { complete(it) }

        if (totpCode == null || totpCode.length != 6 || totpCode.any { it !in '0'..'9' }) {
            return Result.failure(AppException(AppError.TwoFactorInvalid))
        }
        return api.login(
            BackendLoginRequestDto(
                username = username.trim(),
                password = password,
                totpCode = totpCode,
                deviceId = deviceId(),
                deviceName = platform.model,
                deviceType = platform.kind.name,
            ),
        ).onFailure {
            if (it.asAppError() == AppError.DeviceRevoked) endSession(AppError.DeviceRevoked)
        }.mapCatching { response ->
            val user = response.user.toDomain()
            api.forgetCachedTokens()
            tokens.save(AuthTokens(response.accessToken, response.refreshToken))
            signedIn(user)
            LoginStep.Done
        }
    }

    override suspend fun verifyTwoFactor(challengeId: String, code: String): Result<LoginStep> =
        api.verifyTwoFactor(challengeId, code).mapCatching { complete(it) }

    override suspend fun logout() {
        if (config.useBackendApi) {
            tokens.read()?.let { api.logout(it.refreshToken) }
        } else {
            api.logout()
        }
        endSession(reason = null)
    }

    /** NFT-3.6: called when the app returns to the foreground. */
    override suspend fun checkInactivity() {
        if (_state.value is SessionState.LoggedIn && inactivity.isExpired()) endSession(AppError.SessionExpired)
    }

    override fun onUserActivity() = inactivity.touch()

    private suspend fun complete(response: LoginResponseDto): LoginStep = when (response.status) {
        LoginStatusDto.TWO_FACTOR_REQUIRED ->
            LoginStep.NeedsTwoFactor(response.challengeId ?: throw AppException(AppError.Unknown("missing challengeId")))
        LoginStatusDto.OK -> {
            val pair = response.tokens ?: throw AppException(AppError.Unknown("missing tokens"))
            tokens.save(AuthTokens(pair.accessToken, pair.refreshToken))
            registerDeviceOnce().getOrThrow()
            signedIn(api.me().getOrThrow().toDomain())
            LoginStep.Done
        }
    }

    private suspend fun registerDeviceOnce(): Result<Unit> {
        if (secureStore.get(KEY_DEVICE_REGISTERED) == "true") return Result.success(Unit)
        return api.registerDevice(
            DeviceRegistrationDto(
                deviceId = deviceId(),
                platform = platform.kind.name,
                model = platform.model,
                osVersion = platform.osVersion,
                appVersion = config.appVersion,
            ),
        ).map { secureStore.put(KEY_DEVICE_REGISTERED, "true") }
    }

    private fun deviceId(): String =
        secureStore.get(KEY_DEVICE_ID) ?: Uuid.random().toString().also { secureStore.put(KEY_DEVICE_ID, it) }

    private fun signedIn(user: User) {
        // K6.1: another person on this phone must not see the previous user's sessions or unsent counts.
        val previous = secureStore.get(KEY_LAST_USER_ID)
        if (previous != null && previous != user.id) wipeLocalData()
        secureStore.put(KEY_LAST_USER_ID, user.id)
        secureStore.put(KEY_USER, AppJson.encodeToString(User.serializer(), user))
        inactivity.configure(user.sessionTimeoutMinutes)
        inactivity.touch()
        _state.value = SessionState.LoggedIn(user)
    }

    private suspend fun endSession(reason: AppError?) = mutex.withLock {
        api.forgetCachedTokens()
        tokens.clear()
        secureStore.remove(KEY_USER)
        secureStore.remove("draft.initialLabeling.v1") // drafts belong to the user who made them
        if (reason == AppError.DeviceRevoked) {
            // NFT-3.8: revoked phone keeps nothing, not even its device ID or the database key.
            wipeLocalData()
            secureStore.clear()
        }
        Napier.i("Session ended: ${reason ?: "logout"}", tag = "Session")
        _state.value = SessionState.LoggedOut(reason)
    }

    private fun cachedUser(): User? =
        secureStore.get(KEY_USER)?.let { runCatching { AppJson.decodeFromString(User.serializer(), it) }.getOrNull() }

    private companion object {
        const val KEY_USER = "session.user"
        const val KEY_LAST_USER_ID = "session.lastUserId"
        const val KEY_DEVICE_ID = "device.id"
        const val KEY_DEVICE_REGISTERED = "device.registered"
    }
}

internal fun CurrentUserDto.toDomain() = User(
    id = id,
    fullName = fullName,
    position = position,
    department = department,
    roles = roles.mapNotNull(Role::parse).toSet(),
    sessionTimeoutMinutes = sessionTimeoutMinutes,
)

private fun BackendUserDto.toDomain() = User(
    id = id,
    fullName = username,
    position = null,
    department = null,
    roles = roles.mapNotNull { wireRole ->
        when (val name = wireRole.removePrefix("ROLE_")) {
            "RECTOR", "VICE_RECTOR" -> Role.MANAGEMENT
            else -> Role.parse(name)
        }
    }.toSet(),
    sessionTimeoutMinutes = 30,
    employeeId = employeeId,
)
