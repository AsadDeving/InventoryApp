package uz.ttpu.inventar.testing

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.FakeTokenStore
import uz.ttpu.inventar.data.remote.createHttpClient

/**
 * A real app HttpClient over Ktor's MockEngine. [handler] gets the path without `/api/v1/`
 * and returns a response; [requests] records every call for assertions.
 */
class MockHttp(private val handler: MockRequestHandleScope.(path: String, request: HttpRequestData) -> HttpResponseData) {
    val requests = mutableListOf<HttpRequestData>()
    val paths: List<String> get() = requests.map { it.method.value + " " + it.url.encodedPath.removePrefix("/api/v1/") }

    /** JSON body of the n-th request, for asserting what was sent. */
    fun body(n: Int): String = (requests[n].body as? TextContent)?.text.orEmpty()

    private val engine = MockEngine { request ->
        requests += request
        handler(request.url.encodedPath.removePrefix("/api/v1/"), request)
    }

    val client: HttpClient = createHttpClient(engine, ApiConfig("https://test.local/", "t"), FakeTokenStore(AuthTokens("a", "r"))) {}

    companion object {
        val JSON = headersOf(HttpHeaders.ContentType, "application/json")
        private val PROBLEM = headersOf(HttpHeaders.ContentType, "application/problem+json")

        fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(body, status, JSON)
        fun MockRequestHandleScope.noContent() = respond("", HttpStatusCode.NoContent)
        fun MockRequestHandleScope.notFound() = respond("", HttpStatusCode.NotFound)
        fun MockRequestHandleScope.problem(status: HttpStatusCode, code: String) =
            respond("""{"status":${status.value},"title":"x","code":"$code"}""", status, PROBLEM)
    }
}

/** Compact JSON for an ItemSummary in mock responses. */
fun itemJson(id: String, status: String = "IN_USE", name: String = "Item $id", room: String? = null): String =
    """{"id":"$id","name":"$name","inventoryNumber":"TTPU-$id","status":"$status"${room?.let { ",\"roomName\":\"$it\"" } ?: ""}}"""
