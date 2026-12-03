package uz.ttpu.inventar.presentation.label

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.label.LabelCheck
import uz.ttpu.inventar.domain.label.LabelVerifier
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.FakeTokenStore
import uz.ttpu.inventar.data.remote.LabelApi
import uz.ttpu.inventar.data.remote.createHttpClient
import uz.ttpu.inventar.platform.ScanFeedback
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LabelVerifierTest {
    private val verifier = LabelVerifier(QrParser(setOf("inventar.ttpu.uz")))

    @Test
    fun matchWrongRoomAndForeign() {
        assertEquals(LabelCheck.Match, verifier.check("AV-1", "https://inventar.ttpu.uz/a/av-1"))
        assertEquals(LabelCheck.WrongItem("AV-2"), verifier.check("AV-1", "https://inventar.ttpu.uz/a/AV-2"))
        assertEquals(LabelCheck.RoomCode, verifier.check("AV-1", "https://inventar.ttpu.uz/r/B-105"))
        assertEquals(LabelCheck.Foreign, verifier.check("AV-1", "https://other.org/a/AV-1"))
        assertEquals("AV-2", verifier.itemId("https://inventar.ttpu.uz/a/AV-2"))
        assertNull(verifier.itemId("https://inventar.ttpu.uz/r/B-105"))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LabelVerificationViewModelTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val queue = """[{"id":"AV-1","name":"Monitor","inventoryNumber":"TTPU-AV-1","status":"IN_WAREHOUSE"},
        {"id":"AV-2","name":"Printer","inventoryNumber":"TTPU-AV-2","status":"IN_WAREHOUSE"}]"""
    private var offline = false
    private val verifyBodies = mutableListOf<String>()
    private val feedback = object : ScanFeedback {
        val events = mutableListOf<String>()
        override fun success() { events += "ok" }
        override fun warning() { events += "warn" }
        override fun error() { events += "error" }
    }

    private val engine = MockEngine { request ->
        val path = request.url.encodedPath
        when {
            path.endsWith("/labeling/queue") -> respond(queue, HttpStatusCode.OK, json)
            path.endsWith("/label-verification") -> {
                verifyBodies += (request.body as TextContent).text
                if (offline) throw IOException("wifi dropped")
                respond("""{"itemId":"AV-1","labeledAt":"2026-11-04T12:00:00+05:00"}""", HttpStatusCode.OK, json)
            }
            else -> respond("", HttpStatusCode.NotFound)
        }
    }
    private val api = LabelApi(createHttpClient(engine, ApiConfig("https://test.local/", "t"), FakeTokenStore(AuthTokens("a", "r"))) {})
    private val label = "https://inventar.ttpu.uz/a/AV-1"
    private lateinit var vm: LabelVerificationViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = LabelVerificationViewModel(uz.ttpu.inventar.data.repository.LabelRepositoryImpl(api), LabelVerifier(QrParser(setOf("inventar.ttpu.uz"))), feedback)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun idle() = vm.state.first { !it.loadingQueue && !it.submitting }

    @Test
    fun matchingLabelIsVerifiedAndLeavesQueue() = runTest {
        idle()
        vm.select(vm.state.value.queue.first())
        vm.onScan(RawScan(label, ScanSource.HID))
        val s = idle()

        assertEquals(LabelCheck.Match, s.check)
        assertEquals(listOf("AV-2"), s.queue.map { it.id })
        assertEquals(1, s.verifiedCount)
        assertEquals(listOf("ok"), feedback.events)
        assertTrue(verifyBodies.single().contains("\"scannedCode\":\"$label\""))
    }

    @Test
    fun swappedLabelIsRejectedAndNothingSent() = runTest {
        idle()
        vm.select(vm.state.value.queue.first())
        vm.onScan(RawScan("https://inventar.ttpu.uz/a/AV-2", ScanSource.HID))

        assertEquals(LabelCheck.WrongItem("AV-2"), vm.state.value.check)
        assertTrue(verifyBodies.isEmpty())
        assertEquals(listOf("error"), feedback.events)
    }

    @Test
    fun scanningFirstPicksTheQueuedItem() = runTest {
        idle()
        vm.onScan(RawScan(label, ScanSource.CAMERA))
        val s = idle()
        assertEquals("AV-1", s.current?.id)
        assertEquals(1, s.verifiedCount)
    }

    @Test
    fun retryAfterNetworkErrorReusesClientId() = runTest {
        idle()
        vm.select(vm.state.value.queue.first())
        offline = true
        vm.onScan(RawScan(label, ScanSource.HID))
        assertEquals(AppError.NoConnection, idle().error)

        offline = false
        vm.retry()
        assertEquals(1, idle().verifiedCount)

        val ids = verifyBodies.map { Regex("\"clientId\":\"([^\"]+)\"").find(it)!!.groupValues[1] }
        assertEquals(2, ids.size)
        assertEquals(ids[0], ids[1], "same idempotency key on retry")
    }

    @Test
    fun cameraBurstSubmitsOnce() = runTest {
        idle()
        vm.select(vm.state.value.queue.first())
        repeat(4) { vm.onCameraCode(label) }
        idle()
        assertEquals(1, verifyBodies.size)
    }
}
