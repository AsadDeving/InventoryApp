package uz.ttpu.inventar.data.remote

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.data.remote.dto.ProblemDto
import uz.ttpu.inventar.data.remote.dto.RefreshRequestDto
import uz.ttpu.inventar.data.remote.dto.TokenPairDto

/** One JSON setup for the whole app: tolerate new server fields so old app versions keep working. */
val AppJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

internal object ApiPaths {
    const val LOGIN = "api/v1/auth/login"
    const val TWO_FACTOR = "api/v1/auth/2fa"
    const val REFRESH = "api/v1/auth/refresh"
    const val LOGOUT = "api/v1/auth/logout"
    const val DEVICES = "api/v1/devices"
    const val ME = "api/v1/me"

    /** Requests that must NOT carry the bearer token (they are how you get one). */
    fun isPublic(encodedPath: String): Boolean =
        listOf(LOGIN, TWO_FACTOR, REFRESH).any { encodedPath.endsWith(it) }
}

/**
 * Builds the single [HttpClient] used by all API classes (K1.2).
 *
 * Auth rules from the plan:
 * - attach the access token to every non-public request;
 * - on 401, refresh **once**; if refresh fails, clear tokens and call [onSessionExpired] (→ login screen);
 * - non-2xx responses become [AppException] with a mapped [uz.ttpu.inventar.core.AppError].
 */
fun createHttpClient(
    engine: HttpClientEngine,
    config: ApiConfig,
    tokenStore: TokenStore,
    onSessionExpired: suspend () -> Unit,
): HttpClient = HttpClient(engine) {
    expectSuccess = false

    install(ContentNegotiation) {
        json(AppJson)
        json(AppJson, contentType = ContentType("application", "problem+json"))
    }
    install(HttpTimeout) {
        requestTimeoutMillis = config.requestTimeoutMillis
        connectTimeoutMillis = config.connectTimeoutMillis
    }
    install(Logging) {
        // INFO = method, URL, status only. Bodies and headers can contain tokens or personal data (K6.1).
        level = if (config.logHttp) LogLevel.INFO else LogLevel.NONE
        logger = object : Logger {
            override fun log(message: String) = Napier.d(message, tag = "HTTP")
        }
        sanitizeHeader { it == HttpHeaders.Authorization }
    }
    install(Auth) {
        bearer {
            sendWithoutRequest { request -> !ApiPaths.isPublic(request.url.encodedPathSegments.joinToString("/")) }
            loadTokens {
                tokenStore.read()?.let { BearerTokens(it.accessToken, it.refreshToken) }
            }
            refreshTokens {
                val refreshToken = oldTokens?.refreshToken
                val fresh = refreshToken?.let {
                    runCatching {
                        val response = client.post(ApiPaths.REFRESH) {
                            markAsRefreshTokenRequest()
                            contentType(ContentType.Application.Json)
                            setBody(RefreshRequestDto(it))
                        }
                        if (response.status.isSuccess()) response.body<TokenPairDto>() else null
                    }.getOrNull()
                }
                if (fresh == null) {
                    tokenStore.clear()
                    onSessionExpired()
                    null
                } else {
                    tokenStore.save(AuthTokens(fresh.accessToken, fresh.refreshToken))
                    BearerTokens(fresh.accessToken, fresh.refreshToken)
                }
            }
        }
    }
    HttpResponseValidator {
        validateResponse { response ->
            if (!response.status.isSuccess()) {
                val problem = runCatching { AppJson.decodeFromString<ProblemDto>(response.bodyAsText()) }.getOrNull()
                throw AppException(problemToAppError(response.status.value, problem))
            }
        }
    }
    defaultRequest {
        url(config.baseUrl)
        contentType(ContentType.Application.Json)
    }
}
