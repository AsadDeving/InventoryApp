package uz.ttpu.inventar.data.remote

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.data.remote.dto.LoginStatusDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthApiTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val problem = headersOf(HttpHeaders.ContentType, "application/problem+json")

    private val user = """{"id":"u-42","fullName":"Jasur Karimov","roles":["RESPONSIBLE_PERSON"],"sessionTimeoutMinutes":30}"""

    private class Harness(
        val api: AuthApi,
        val tokens: FakeTokenStore,
        val requests: MutableList<HttpRequestData>,
        var expiredCalls: Int = 0,
    )

    private fun harness(
        tokens: FakeTokenStore = FakeTokenStore(),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): Harness {
        val requests = mutableListOf<HttpRequestData>()
        lateinit var h: Harness
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        val client = createHttpClient(
            engine = engine,
            config = ApiConfig(baseUrl = "https://test.local/", appVersion = "test"),
            tokenStore = tokens,
            onSessionExpired = { h.expiredCalls++ },
        )
        h = Harness(AuthApi(client), tokens, requests)
        return h
    }

    @Test
    fun loginParsesTokensAndSendsNoBearer() = runTest {
        val h = harness(FakeTokenStore(AuthTokens("stale", "stale-r"))) {
            respond(
                """{"status":"OK","tokens":{"accessToken":"a1","refreshToken":"r1","expiresInSeconds":900}}""",
                HttpStatusCode.OK, json,
            )
        }

        val result = h.api.login("jkarimov", "secret").getOrThrow()

        assertEquals(LoginStatusDto.OK, result.status)
        assertEquals("a1", result.tokens?.accessToken)
        val sent = h.requests.single()
        assertTrue(sent.url.encodedPath.endsWith("/api/v1/auth/login"))
        assertNull(sent.headers[HttpHeaders.Authorization], "login must not carry an old token")
        assertTrue((sent.body as TextContent).text.contains("\"username\":\"jkarimov\""))
    }

    @Test
    fun loginReportsTwoFactorChallenge() = runTest {
        val h = harness { respond("""{"status":"TWO_FACTOR_REQUIRED","challengeId":"ch-1"}""", HttpStatusCode.OK, json) }

        val result = h.api.login("admin", "secret").getOrThrow()

        assertEquals(LoginStatusDto.TWO_FACTOR_REQUIRED, result.status)
        assertEquals("ch-1", result.challengeId)
    }

    @Test
    fun problemCodesMapToAppErrors() = runTest {
        val cases = mapOf(
            """{"status":401,"title":"x","code":"INVALID_CREDENTIALS"}""" to AppError.InvalidCredentials,
            """{"status":423,"title":"x","code":"ACCOUNT_LOCKED"}""" to AppError.AccountLocked,
            """{"status":401,"title":"x","code":"TWO_FACTOR_INVALID"}""" to AppError.TwoFactorInvalid,
        )
        for ((body, expected) in cases) {
            val h = harness { respond(body, HttpStatusCode.Unauthorized, problem) }
            val error = h.api.login("u", "p").exceptionOrNull()!!.asAppError()
            assertEquals(expected, error, body)
        }
    }

    @Test
    fun statusFallbackWhenNoProblemCode() = runTest {
        val h = harness { respond("oops", HttpStatusCode.ServiceUnavailable) }
        assertEquals(AppError.Server(503), h.api.login("u", "p").exceptionOrNull()!!.asAppError())
    }

    @Test
    fun ioFailureIsNoConnection() = runTest {
        val h = harness { throw IOException("network down") }
        assertEquals(AppError.NoConnection, h.api.login("u", "p").exceptionOrNull()!!.asAppError())
    }

    @Test
    fun authorizedCallSendsBearerToken() = runTest {
        val h = harness(FakeTokenStore(AuthTokens("a1", "r1"))) { respond(user, HttpStatusCode.OK, json) }

        assertEquals("Jasur Karimov", h.api.me().getOrThrow().fullName)
        assertEquals("Bearer a1", h.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun expiredAccessTokenIsRefreshedOnceAndRequestRetried() = runTest {
        val h = harness(FakeTokenStore(AuthTokens("old", "r1"))) { request ->
            val path = request.url.encodedPath
            val auth = request.headers[HttpHeaders.Authorization]
            when {
                path.endsWith("/auth/refresh") ->
                    respond("""{"accessToken":"new","refreshToken":"r2","expiresInSeconds":900}""", HttpStatusCode.OK, json)
                auth == "Bearer new" -> respond(user, HttpStatusCode.OK, json)
                else -> respond(
                    """{"status":401,"title":"expired","code":"TOKEN_EXPIRED"}""",
                    HttpStatusCode.Unauthorized,
                    headersOf(HttpHeaders.ContentType to listOf("application/problem+json"), HttpHeaders.WWWAuthenticate to listOf("Bearer")),
                )
            }
        }

        assertTrue(h.api.me().isSuccess)
        assertEquals(AuthTokens("new", "r2"), h.tokens.tokens, "rotated tokens must be persisted")
        assertEquals(1, h.requests.count { it.url.encodedPath.endsWith("/auth/refresh") })
        assertEquals(0, h.expiredCalls)
    }

    @Test
    fun failedRefreshClearsTokensAndExpiresSession() = runTest {
        val unauthorized = headersOf(
            HttpHeaders.ContentType to listOf("application/problem+json"),
            HttpHeaders.WWWAuthenticate to listOf("Bearer"),
        )
        val h = harness(FakeTokenStore(AuthTokens("old", "revoked"))) {
            respond("""{"status":401,"title":"expired","code":"TOKEN_EXPIRED"}""", HttpStatusCode.Unauthorized, unauthorized)
        }

        val error = h.api.me().exceptionOrNull()!!.asAppError()

        assertEquals(AppError.SessionExpired, error)
        assertNull(h.tokens.tokens)
        assertEquals(1, h.expiredCalls)
        assertFalse(h.requests.count { it.url.encodedPath.endsWith("/auth/refresh") } > 1, "refresh only once")
    }
}
