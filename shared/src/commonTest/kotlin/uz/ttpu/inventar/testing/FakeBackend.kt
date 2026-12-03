package uz.ttpu.inventar.testing

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.io.IOException
import uz.ttpu.inventar.domain.auth.InactivityTimer
import uz.ttpu.inventar.data.local.SecureTokenStore
import uz.ttpu.inventar.data.repository.SessionRepositoryImpl
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthApi
import uz.ttpu.inventar.data.remote.SessionEvents
import uz.ttpu.inventar.data.remote.createHttpClient
import kotlin.time.TestTimeSource

/**
 * A scriptable in-memory backend for the auth endpoints, wired through the real
 * HttpClient + SessionRepository so tests exercise the same code path as the app.
 */
class FakeBackend(scope: CoroutineScope, useBackendApi: Boolean = false) {
    var twoFactorRequired = false
    var loginFails: String? = null // problem code, e.g. "INVALID_CREDENTIALS"
    var meFails: String? = null
    var offline = false
    var revokedDeviceId: String? = null
    /** K6.1: how often the offline database was wiped. */
    var wipes = 0
    var userId = "u-42"
    val calls = mutableListOf<String>()
    val requests = mutableListOf<HttpRequestData>()

    val secureStore = FakeSecureStore()
    val clock = TestTimeSource()
    val events = SessionEvents()

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val problem = headersOf(
        HttpHeaders.ContentType to listOf("application/problem+json"),
        HttpHeaders.WWWAuthenticate to listOf("Bearer"),
    )
    private val tokens = """{"accessToken":"a1","refreshToken":"r1","expiresInSeconds":900}"""

    private val engine = MockEngine { request ->
        val path = request.url.encodedPath.removePrefix("/api/v1/")
        calls += path
        requests += request
        if (offline) throw IOException("offline")
        when (path) {
            "auth/login" -> when {
                loginFails != null -> respond("""{"status":401,"title":"x","code":"$loginFails"}""", HttpStatusCode.Unauthorized, problem)
                useBackendApi -> respond(
                    """{"accessToken":"a1","refreshToken":"r1","tokenType":"Bearer","expiresIn":900,
                        "user":{"id":"$userId","username":"jkarimov","employeeId":"employee-1",
                        "roles":["ROLE_WAREHOUSE_MANAGER","ROLE_RECTOR","ROLE_AUDITOR"]}}""",
                    HttpStatusCode.OK, json,
                )
                twoFactorRequired -> respond("""{"status":"TWO_FACTOR_REQUIRED","challengeId":"ch-1"}""", HttpStatusCode.OK, json)
                else -> respond("""{"status":"OK","tokens":$tokens}""", HttpStatusCode.OK, json)
            }
            "auth/2fa" -> respond("""{"status":"OK","tokens":$tokens}""", HttpStatusCode.OK, json)
            "devices" -> respond("""{"deviceId":"d"}""", HttpStatusCode.OK, json)
            "security/devices" -> respond(
                revokedDeviceId?.let { """[{"deviceId":"$it","revoked":true}]""" } ?: "[]",
                HttpStatusCode.OK, json,
            )
            "me" -> meFails?.let { code ->
                respond("""{"status":403,"title":"x","code":"$code"}""", HttpStatusCode.Forbidden, problem)
            } ?: respond(
                """{"id":"$userId","fullName":"Jasur Karimov","roles":["RESPONSIBLE_PERSON","NEW_FUTURE_ROLE"],"sessionTimeoutMinutes":15}""",
                HttpStatusCode.OK, json,
            )
            "auth/logout" -> respond("", HttpStatusCode.NoContent)
            "auth/refresh" -> respond("""{"status":401,"title":"x"}""", HttpStatusCode.Unauthorized, problem)
            else -> respond("", HttpStatusCode.NotFound)
        }
    }

    val tokenStore = SecureTokenStore(secureStore)
    private val config = ApiConfig(baseUrl = "https://test.local/", appVersion = "0.1.0", useBackendApi = useBackendApi)
    private val client = createHttpClient(engine, config, tokenStore) { events.notifyExpired() }

    val session = SessionRepositoryImpl(
        api = AuthApi(client),
        tokens = tokenStore,
        secureStore = secureStore,
        platform = FakePlatform,
        config = config,
        events = events,
        inactivity = InactivityTimer(clock),
        scope = scope,
        wipeLocalData = { wipes++ },
    )
}
