package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.data.remote.dto.BackendDeviceDto
import uz.ttpu.inventar.data.remote.dto.BackendLoginRequestDto
import uz.ttpu.inventar.data.remote.dto.BackendLoginResponseDto
import uz.ttpu.inventar.data.remote.dto.CurrentUserDto
import uz.ttpu.inventar.data.remote.dto.DeviceRegisteredDto
import uz.ttpu.inventar.data.remote.dto.DeviceRegistrationDto
import uz.ttpu.inventar.data.remote.dto.LoginRequestDto
import uz.ttpu.inventar.data.remote.dto.LoginResponseDto
import uz.ttpu.inventar.data.remote.dto.RefreshRequestDto
import uz.ttpu.inventar.data.remote.dto.TwoFactorRequestDto

/**
 * Auth endpoints for the mobile draft and the backend export (`api-docs.json`).
 * Every function returns [Result]; failures carry an [uz.ttpu.inventar.core.AppException].
 */
class AuthApi(private val client: HttpClient) {

    suspend fun login(username: String, password: String): Result<LoginResponseDto> = apiCall {
        client.post(ApiPaths.LOGIN) {
            withoutBearerAuth()
            setBody(LoginRequestDto(username, password))
        }.body()
    }

    internal suspend fun login(request: BackendLoginRequestDto): Result<BackendLoginResponseDto> = apiCall {
        try {
            client.post(ApiPaths.LOGIN) {
                withoutBearerAuth()
                setBody(request)
            }.body()
        } catch (failure: AppException) {
            // The backend uses one 401 for a wrong password or a wrong TOTP code.
            if (failure.error == AppError.SessionExpired) throw AppException(AppError.InvalidSignIn)
            throw failure
        }
    }

    suspend fun verifyTwoFactor(challengeId: String, code: String): Result<LoginResponseDto> = apiCall {
        client.post(ApiPaths.TWO_FACTOR) {
            withoutBearerAuth()
            setBody(TwoFactorRequestDto(challengeId, code))
        }.body()
    }

    suspend fun registerDevice(registration: DeviceRegistrationDto): Result<DeviceRegisteredDto> = apiCall {
        client.post(ApiPaths.DEVICES) { setBody(registration) }.body()
    }

    suspend fun me(): Result<CurrentUserDto> = apiCall {
        client.get(ApiPaths.ME).body()
    }

    internal suspend fun checkDevice(deviceId: String): Result<Unit> = apiCall {
        val devices = client.get(ApiPaths.BACKEND_DEVICES).body<List<BackendDeviceDto>>()
        if (devices.any { it.deviceId == deviceId && it.revoked }) throw AppException(AppError.DeviceRevoked)
    }

    suspend fun logout(refreshToken: String? = null): Result<Unit> = apiCall {
        client.post(ApiPaths.LOGOUT) {
            if (refreshToken != null) {
                withoutBearerAuth()
                setBody(RefreshRequestDto(refreshToken))
            }
        }
        Unit
    }.also { forgetCachedTokens() }

    /** Ktor caches tokens after loadTokens; drop them so the next user doesn't reuse the old ones. */
    fun forgetCachedTokens() {
        client.authProvider<BearerAuthProvider>()?.clearToken()
    }
}
