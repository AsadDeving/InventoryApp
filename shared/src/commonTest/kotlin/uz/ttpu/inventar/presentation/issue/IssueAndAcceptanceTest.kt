package uz.ttpu.inventar.presentation.issue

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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.presentation.acceptance.AcceptanceMode
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.FakeTokenStore
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.MovementApi
import uz.ttpu.inventar.data.repository.ItemRepositoryImpl
import uz.ttpu.inventar.data.repository.MovementRepositoryImpl
import uz.ttpu.inventar.data.remote.createHttpClient
import uz.ttpu.inventar.platform.ScanFeedback
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IssueAndAcceptanceTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val problem = headersOf(HttpHeaders.ContentType, "application/problem+json")
    private var itemStatus = "IN_WAREHOUSE"
    private var offline = false
    private var wrongCode = false
    private val posts = mutableMapOf<String, MutableList<String>>()
    private val feedback = object : ScanFeedback {
        override fun success() {}
        override fun warning() {}
        override fun error() {}
    }

    private val pending = """[{"issueId":"I-1","item":{"id":"A1","name":"Monitor","inventoryNumber":"TTPU-AV-1","status":"IN_TRANSIT"},
        "room":{"id":"B-105","name":"105-xona"},"fromName":"Dilnoza Yusupova","issuedAt":"2026-11-03T10:00:00+05:00"}]"""

    private val engine = MockEngine { request ->
        val path = request.url.encodedPath
        val body = (request.body as? TextContent)?.text
        if (body != null) posts.getOrPut(path.substringAfterLast("/v1/")) { mutableListOf() } += body
        if (offline) throw IOException("offline")
        when {
            path.endsWith("/items/A1") -> respond(
                """{"id":"A1","name":"Monitor","inventoryNumber":"TTPU-AV-1","category":"x","status":"$itemStatus","condition":"GOOD"}""",
                HttpStatusCode.OK, json,
            )
            path.endsWith("/employees") -> respond(
                """[{"id":"E-7","fullName":"Jasur Karimov","department":"Kompyuter muhandisligi"}]""", HttpStatusCode.OK, json,
            )
            path.endsWith("/transfers") -> respond("""{"transferId":"T-1"}""", HttpStatusCode.OK, json)
            path.endsWith("/issues") -> respond("""{"issueId":"I-9","status":"IN_TRANSIT"}""", HttpStatusCode.OK, json)
            path.endsWith("/acceptances/pending") -> respond(pending, HttpStatusCode.OK, json)
            path.endsWith("/otp") -> respond("""{"sentTo":"+998 ** *** 12 34","expiresInSeconds":300}""", HttpStatusCode.OK, json)
            path.endsWith("/confirm") ->
                if (wrongCode) respond("""{"status":401,"title":"x","code":"TWO_FACTOR_INVALID"}""", HttpStatusCode.Unauthorized, problem)
                else respond("", HttpStatusCode.NoContent)
            path.endsWith("/reject") -> respond("", HttpStatusCode.NoContent)
            else -> respond("", HttpStatusCode.NotFound)
        }
    }
    private val client = createHttpClient(engine, ApiConfig("https://test.local/", "t"), FakeTokenStore(AuthTokens("a", "r"))) {}
    private val parser = QrParser(setOf("inventar.ttpu.uz"))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun scan(path: String) = RawScan("https://inventar.ttpu.uz/$path", ScanSource.HID)

    // ---- Warehouse: issue ----

    @Test
    fun issueFlowSendsItemRoomRecipientAndBasis() = runTest {
        val vm = IssueViewModel(MovementKind.ISSUE, ItemRepositoryImpl(ItemApi(client)), MovementRepositoryImpl(MovementApi(client)), parser, feedback)
        vm.onScan(scan("r/B-105"))
        assertEquals(IssueNotice.ExpectedItem, vm.state.value.notice, "item first")

        vm.onScan(scan("a/A1"))
        vm.state.first { it.step == IssueStep.SCAN_ROOM }
        vm.onScan(scan("r/B-105"))
        assertEquals(IssueStep.PICK_RECIPIENT, vm.state.value.step)

        vm.onQueryChanged("Jas")
        advanceUntilIdle()
        val employee = vm.state.first { it.employees.isNotEmpty() }.employees.single()
        vm.pickRecipient(employee)

        assertFalse(vm.state.value.canSend, "FT-5.1: basis required")
        vm.onServiceLetterChanged("XX-2026/154")
        assertTrue(vm.state.value.canSend)
        vm.send()
        vm.state.first { it.step == IssueStep.DONE }

        val body = posts["issues"]!!.single()
        listOf("\"itemId\":\"A1\"", "\"roomId\":\"B-105\"", "\"recipientId\":\"E-7\"", "\"serviceLetterNumber\":\"XX-2026/154\"")
            .forEach { assertTrue(body.contains(it), "$it in $body") }
    }

    @Test
    fun itemNotInWarehouseCannotBeIssued() = runTest {
        itemStatus = "IN_USE"
        val vm = IssueViewModel(MovementKind.ISSUE, ItemRepositoryImpl(ItemApi(client)), MovementRepositoryImpl(MovementApi(client)), parser, feedback)
        vm.onScan(scan("a/A1"))
        val s = vm.state.first { !it.loading && it.notice != null }
        assertEquals(IssueNotice.NotInWarehouse(AccountStatus.IN_USE), s.notice)
        assertEquals(IssueStep.SCAN_ITEM, s.step)
    }

    @Test
    fun transferNeedsItemInUseAndNoBasis() = runTest {
        val vm = IssueViewModel(MovementKind.TRANSFER, ItemRepositoryImpl(ItemApi(client)), MovementRepositoryImpl(MovementApi(client)), parser, feedback)
        vm.onScan(scan("a/A1"))
        assertEquals(IssueNotice.NotInWarehouse(AccountStatus.IN_WAREHOUSE), vm.state.first { !it.loading && it.notice != null }.notice, "warehouse item can't be transferred")

        itemStatus = "IN_USE"
        vm.onScan(scan("a/A1"))
        vm.state.first { it.step == IssueStep.SCAN_ROOM }
        vm.onScan(scan("r/C-210"))
        vm.onQueryChanged("Jas")
        advanceUntilIdle()
        vm.pickRecipient(vm.state.first { it.employees.isNotEmpty() }.employees.single())
        assertTrue(vm.state.value.canSend, "FT-6.1: no service letter needed")
        vm.onReasonChanged("Kafedra ko'chdi")
        vm.send()
        vm.state.first { it.step == IssueStep.DONE }
        val body = posts["transfers"]!!.single()
        listOf("\"roomId\":\"C-210\"", "\"newResponsibleId\":\"E-7\"", "\"reason\":\"Kafedra ko'chdi\"").forEach { assertTrue(body.contains(it), body) }
    }

    @Test
    fun transferPreloadsItemDirectlyIntoRoomStep() = runTest {
        itemStatus = "IN_USE"
        val vm = IssueViewModel(MovementKind.TRANSFER, ItemRepositoryImpl(ItemApi(client)), MovementRepositoryImpl(MovementApi(client)), parser, feedback)
        vm.preloadItem("A1")
        val loaded = vm.state.first { it.step == IssueStep.SCAN_ROOM }
        assertEquals("A1", loaded.item?.id)
    }

    @Test
    fun exceptionNeedsANote() {
        val s = IssueUiState(isException = true, exceptionNote = "ok")
        assertFalse(s.basis.isValid)
        assertTrue(s.copy(exceptionNote = "Rektor ruxsati, 03.11").basis.isValid)
    }

    // ---- Recipient: accept / reject ----

    @Test
    fun recipientConfirmsWithOneTimeCode() = runTest {
        val vm = AcceptanceViewModel(MovementRepositoryImpl(MovementApi(client)))
        val item = vm.state.first { !it.loading }.pending.single()
        vm.select(item)
        vm.startConfirm()
        assertEquals("+998 ** *** 12 34", vm.state.first { it.otp != null }.otp?.sentTo)

        vm.onCodeChanged("12 34 56")
        assertTrue(vm.state.value.canConfirm)
        vm.confirm()
        val done = vm.state.first { it.lastDone != null }
        assertTrue(done.pending.isEmpty())
        assertEquals(true, done.lastDone?.second)
        assertTrue(posts["acceptances/I-1/confirm"]!!.single().contains("\"code\":\"123456\""))
    }

    @Test
    fun wrongCodeKeepsScreenAndRetryReusesClientId() = runTest {
        wrongCode = true
        val vm = AcceptanceViewModel(MovementRepositoryImpl(MovementApi(client)))
        vm.select(vm.state.first { !it.loading }.pending.single())
        vm.startConfirm()
        vm.state.first { it.otp != null }
        vm.onCodeChanged("000000")
        vm.confirm()
        val failed = vm.state.first { it.error != null }
        assertEquals(AppError.TwoFactorInvalid, failed.error)
        assertEquals(AcceptanceMode.CONFIRM, failed.mode)
        assertEquals("", failed.code)

        wrongCode = false
        vm.onCodeChanged("123456")
        vm.confirm()
        vm.state.first { it.lastDone != null }
        val ids = posts["acceptances/I-1/confirm"]!!.map { Regex("\"clientId\":\"([^\"]+)\"").find(it)!!.groupValues[1] }
        assertEquals(ids[0], ids[1])
    }

    @Test
    fun rejectNeedsReasonAndRemovesFromList() = runTest {
        val vm = AcceptanceViewModel(MovementRepositoryImpl(MovementApi(client)))
        vm.select(vm.state.first { !it.loading }.pending.single())
        vm.startReject()
        vm.onReasonChanged("yo")
        assertFalse(vm.state.value.canReject)
        vm.onReasonChanged("Ekrani singan keldi")
        vm.reject()
        val done = vm.state.first { it.lastDone != null }
        assertEquals(false, done.lastDone?.second)
        assertTrue(posts["acceptances/I-1/reject"]!!.single().contains("Ekrani singan keldi"))
    }

    @Test
    fun offlineListShowsError() = runTest {
        offline = true
        val vm = AcceptanceViewModel(MovementRepositoryImpl(MovementApi(client)))
        assertEquals(AppError.NoConnection, vm.state.first { !it.loading }.error)
    }
}
