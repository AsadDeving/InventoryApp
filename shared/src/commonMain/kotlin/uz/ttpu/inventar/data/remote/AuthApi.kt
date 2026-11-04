package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import uz.ttpu.inventar.data.remote.dto.CurrentUserDto
import uz.ttpu.inventar.data.remote.dto.DeviceRegisteredDto
import uz.ttpu.inventar.data.remote.dto.DeviceRegistrationDto
import uz.ttpu.inventar.data.remote.dto.LoginRequestDto
import uz.ttpu.inventar.data.remote.dto.LoginResponseDto
import uz.ttpu.inventar.data.remote.dto.TwoFactorRequestDto

/**
 * Auth endpoints from api/openapi.yaml (draft). Hand-written for now; once the backend
 * delivers its openapi.yaml we switch to the generated client (plan K1.2) behind this same API.
 * Every function returns [Result]; failures carry an [uz.ttpu.inventar.core.AppException].
 */
class AuthApi(private val client: HttpClient) {

    suspend fun login(username: String, password: String): Result<LoginResponseDto> = apiCall {
        client.post(ApiPaths.LOGIN) { setBody(LoginRequestDto(username, password)) }.body()
    }

    suspend fun verifyTwoFactor(challengeId: String, code: String): Result<LoginResponseDto> = apiCall {
        client.post(ApiPaths.TWO_FACTOR) { setBody(TwoFactorRequestDto(challengeId, code)) }.body()
    }

    suspend fun registerDevice(registration: DeviceRegistrationDto): Result<DeviceRegisteredDto> = apiCall {
        client.post(ApiPaths.DEVICES) { setBody(registration) }.body()
    }

    suspend fun me(): Result<CurrentUserDto> = apiCall {
        client.get(ApiPaths.ME).body()
    }

    suspend fun logout(): Result<Unit> = apiCall {
        client.post(ApiPaths.LOGOUT)
        Unit
    }.also { forgetCachedTokens() }

    /** Ktor caches tokens after loadTokens; drop them so the next user doesn't reuse the old ones. */
    fun forgetCachedTokens() {
        client.authProvider<BearerAuthProvider>()?.clearToken()
    }
}
