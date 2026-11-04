package uz.ttpu.inventar.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Wire models for api/openapi.yaml (draft). Kept separate from domain models so a contract
// change only touches this file and the mappers.

@Serializable
data class LoginRequestDto(val username: String, val password: String)

@Serializable
data class TwoFactorRequestDto(val challengeId: String, val code: String)

@Serializable
data class RefreshRequestDto(val refreshToken: String)

@Serializable
data class TokenPairDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
)

@Serializable
enum class LoginStatusDto { OK, TWO_FACTOR_REQUIRED }

@Serializable
data class LoginResponseDto(
    val status: LoginStatusDto,
    val tokens: TokenPairDto? = null,
    val challengeId: String? = null,
)

@Serializable
data class DeviceRegistrationDto(
    val deviceId: String,
    val platform: String,
    val model: String,
    val osVersion: String,
    val appVersion: String,
    val pushToken: String? = null,
)

@Serializable
data class DeviceRegisteredDto(val deviceId: String)

@Serializable
data class CurrentUserDto(
    val id: String,
    val fullName: String,
    val position: String? = null,
    val department: String? = null,
    val roles: List<String>,
    val sessionTimeoutMinutes: Int,
)

/** RFC 9457 problem details plus our machine-readable [code]. */
@Serializable
data class ProblemDto(
    val type: String? = null,
    val title: String? = null,
    val status: Int? = null,
    val detail: String? = null,
    @SerialName("code") val code: String? = null,
)
