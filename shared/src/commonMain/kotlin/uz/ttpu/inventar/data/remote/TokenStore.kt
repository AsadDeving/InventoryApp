package uz.ttpu.inventar.data.remote

import kotlinx.serialization.Serializable

/** Access + refresh token. Never logged (K6.1). */
@Serializable
data class AuthTokens(val accessToken: String, val refreshToken: String)

/**
 * Where tokens live between app launches. The real implementation (K1.3) encrypts them with
 * the Android Keystore / iOS Keychain; tests use an in-memory fake.
 */
interface TokenStore {
    suspend fun read(): AuthTokens?
    suspend fun save(tokens: AuthTokens)
    suspend fun clear()
}
