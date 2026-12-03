package uz.ttpu.inventar.domain.sync

import io.ktor.client.request.HttpRequestData
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.data.repository.SyncRepositoryImpl
import uz.ttpu.inventar.domain.auth.LoginStep
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.platform.Connectivity
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.testSqlDriver
import kotlin.test.Test
import kotlin.test.assertEquals

/** K4.3 / FT-9.7 / FT-14.5: ordered, batched, idempotent upload of the outbox. */
class SyncTest {
    private var offline = false

    /** Answers per payload "itemId": a* accepted, d* duplicate, c* conflict, r* rejected, n* no answer. */
    private val http = MockHttp { _, request -> if (offline) throw kotlinx.io.IOException("offline") else json(answer(request)) }

    private fun answer(request: HttpRequestData): String {
        val ops = Json.parseToJsonElement((request.body as TextContent).text).jsonObject["operations"]!!.jsonArray
        val results = ops.mapNotNull { op ->
            val id = op.jsonObject["clientId"]!!.jsonPrimitive.content
            val item = op.jsonObject["payload"]!!.jsonObject["itemId"]!!.jsonPrimitive.content
            val status = when (item.first()) {
                'a' -> "ACCEPTED"; 'd' -> "DUPLICATE"; 'c' -> "CONFLICT"; 'r' -> "REJECTED"; else -> return@mapNotNull null
            }
            """{"clientId":"$id","status":"$status"${if (status == "REJECTED") ",\"message\":\"Xona yopilgan\"" else ""}}"""
        }
        return """{"results":[${results.joinToString(",")}]}"""
    }

    private val local = LocalDatabase(testSqlDriver())
    private val outbox = OutboxRepositoryImpl(local)
    private val sync = SyncRepositoryImpl(CountingApi(http.client), local, batchSize = 2)

    private suspend fun queue(vararg items: String) = items.forEach { outbox.enqueue(OutboxType.COUNT_RESULT, "k:$it", """{"itemId":"$it"}""") }

    private fun sentItemIds(): List<String> = http.requests.indices.flatMap { i ->
        Json.parseToJsonElement(http.body(i)).jsonObject["operations"]!!.jsonArray.map { it.jsonObject["payload"]!!.jsonObject["itemId"]!!.jsonPrimitive.content }
    }

    @Test
    fun uploadsInOrderInBatchesAndClassifiesAnswers() = runTest {
        queue("a1", "d2", "c3", "r4", "a5")
        val report = sync.syncNow().getOrThrow()
        assertEquals(SyncReport(sent = 3, conflicts = 1, rejected = 1, remaining = 0), report)
        assertEquals(listOf("a1", "d2", "c3", "r4", "a5"), sentItemIds(), "order kept across batches of 2")
        assertEquals(3, http.requests.size)

        val rejected = outbox.rejected().first().single()
        assertEquals("Xona yopilgan", rejected.message)
        outbox.retry(rejected.clientId)
        assertEquals(1L, outbox.pendingCount().first())
        outbox.discard(rejected.clientId)
        assertEquals(0L, outbox.pendingCount().first())
    }

    @Test
    fun networkFailureKeepsEverythingAndRetrySendsSameClientIds() = runTest {
        queue("a1", "a2")
        offline = true
        assertEquals(true, sync.syncNow().isFailure)
        assertEquals(2L, outbox.pendingCount().first(), "nothing lost offline")
        offline = false
        sync.syncNow().getOrThrow()
        assertEquals(0L, outbox.pendingCount().first())
        assertEquals(listOf("a1", "a2"), sentItemIds().takeLast(2))
    }

    @Test
    fun unansweredRowStopsThePassToKeepOrder() = runTest {
        queue("n1", "a2")
        val report = sync.syncNow().getOrThrow()
        assertEquals(1, report.sent, "the answered row is done")
        assertEquals(1L, report.remaining, "the unanswered one waits for the next pass")
    }

    @Test
    fun schedulerUploadsWhenBackOnline() = runTest {
        val online = MutableStateFlow(false)
        val session = object : SessionRepository {
            override val state = MutableStateFlow<SessionState>(SessionState.LoggedIn(User("u", "U", null, null, emptySet(), 30)))
            override suspend fun restore() {}
            override suspend fun login(username: String, password: String, totpCode: String?) = Result.success<LoginStep>(LoginStep.Done)
            override suspend fun verifyTwoFactor(challengeId: String, code: String) = Result.success<LoginStep>(LoginStep.Done)
            override suspend fun logout() {}
            override suspend fun checkInactivity() {}
            override fun onUserActivity() {}
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val scheduler = SyncScheduler(sync, outbox, object : Connectivity { override val online = online }, session, scope)
        scheduler.start()
        queue("a1", "a2", "a3")
        withContext(Dispatchers.Default) {
            kotlinx.coroutines.delay(2_000)
            assertEquals(0, http.requests.size, "offline: nothing sent")
            online.value = true
            withTimeout(5_000) { scheduler.status.first { it.lastReport != null } }
        }
        assertEquals(3, scheduler.status.value.lastReport?.sent)
        assertEquals(0L, outbox.pendingCount().first())
        scope.cancel()
    }
}
