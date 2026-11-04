package uz.ttpu.inventar.presentation.labeling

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
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.FakeTokenStore
import uz.ttpu.inventar.data.remote.InitialLabelingApi
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.createHttpClient
import uz.ttpu.inventar.platform.ScanFeedback
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class InitialLabelingViewModelTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val expected = """{"room":{"id":"B-105","name":"105-xona","building":"B blok"},"items":[
        {"item":{"id":"R1","name":"Monitor","inventoryNumber":"TTPU-AV-0001","serialNumber":"SN-MON","status":"IN_USE"}},
        {"item":{"id":"R2","name":"Stol","inventoryNumber":"TTPU-KB-0002","status":"IN_USE"}}]}"""
    private var submitFails = false
    private val submitted = mutableListOf<String>()
    private val feedback = object : ScanFeedback {
        val events = mutableListOf<String>()
        override fun success() { events += "ok" }
        override fun warning() { events += "warn" }
        override fun error() { events += "error" }
    }

    private val engine = MockEngine { request ->
        val path = request.url.encodedPath
        when {
            path.endsWith("/rooms/B-105/expected-items") -> respond(expected, HttpStatusCode.OK, json)
            path.endsWith("/initial-labeling/rooms/B-105") -> {
                submitted += (request.body as TextContent).text
                if (submitFails) throw IOException("no wifi")
                respond("""{"linked":1,"extras":1,"missing":1}""", HttpStatusCode.OK, json)
            }
            path.endsWith("/items") -> respond(
                """[{"id":"R9","name":"Proyektor","inventoryNumber":"TTPU-AV-0099","status":"IN_USE","roomName":"A-201"}]""",
                HttpStatusCode.OK, json,
            )
            else -> respond("", HttpStatusCode.NotFound)
        }
    }
    private val client = createHttpClient(engine, ApiConfig("https://test.local/", "t"), FakeTokenStore(AuthTokens("a", "r"))) {}
    private lateinit var vm: InitialLabelingViewModel
    private val store = uz.ttpu.inventar.testing.FakeSecureStore()
    private fun newVm() = InitialLabelingViewModel(
        uz.ttpu.inventar.data.repository.InitialLabelingRepositoryImpl(InitialLabelingApi(client)), uz.ttpu.inventar.data.repository.ItemRepositoryImpl(ItemApi(client)), QrParser(setOf("inventar.ttpu.uz")), feedback,
        uz.ttpu.inventar.data.local.SecureInitialLabelingDraftStore(store),
    )

    private val room = RawScan("https://inventar.ttpu.uz/r/B-105", ScanSource.HID)
    private fun label(id: String) = RawScan("https://inventar.ttpu.uz/a/$id", ScanSource.HID)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = newVm()
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun await(step: LabelingStep) = vm.state.first { it.step == step }

    @Test
    fun mustScanRoomFirst() = runTest {
        vm.onScan(label("L-1"))
        assertEquals(LabelingNotice.NotARoom, vm.state.value.notice)
        assertEquals(LabelingStep.SCAN_ROOM, vm.state.value.step)
    }

    @Test
    fun fullRoomFlowSendsLinksExtrasAndMissing() = runTest {
        vm.onScan(room)
        assertEquals(2, await(LabelingStep.SCAN_LABEL).expectedCount)

        vm.onScan(label("L-1"))
        assertEquals(LabelingStep.LINK_LABEL, vm.state.value.step)
        vm.onQueryChanged("sn-mon")
        vm.link(vm.state.value.candidates.single())

        vm.onScan(label("L-2"))
        vm.markExtra("Kreslo")

        vm.review()
        assertEquals(listOf("R2"), vm.state.value.missing.map { it.id })
        vm.submit()
        await(LabelingStep.DONE)

        val body = submitted.single()
        assertTrue(body.contains("{\"labelId\":\"L-1\",\"itemId\":\"R1\"}"), body)
        assertTrue(body.contains("{\"labelId\":\"L-2\",\"description\":\"Kreslo\"}"), body)
        assertTrue(body.contains("\"missingItemIds\":[\"R2\"]"), body)
    }

    @Test
    fun reusedLabelIsRefused() = runTest {
        vm.onScan(room)
        await(LabelingStep.SCAN_LABEL)
        vm.onScan(label("L-1"))
        vm.markExtra("Kreslo")
        vm.onScan(label("L-1"))
        assertEquals(LabelingNotice.LabelAlreadyUsed("L-1"), vm.state.value.notice)
        assertEquals(LabelingStep.SCAN_LABEL, vm.state.value.step)
    }

    @Test
    fun movedObjectFoundByServerSearch() = runTest {
        vm.onScan(room)
        await(LabelingStep.SCAN_LABEL)
        vm.onScan(label("L-7"))
        vm.onQueryChanged("AV-0099")
        assertTrue(vm.state.value.candidates.isEmpty(), "not in this room's list")
        vm.searchEverywhere()
        val hit = vm.state.first { it.candidates.isNotEmpty() }.candidates.single()
        vm.link(hit)
        assertEquals(listOf("L-7" to hit), vm.state.value.links)
    }

    @Test
    fun unsentRoomSurvivesAppRestartAndKeepsClientId() = runTest {
        vm.onScan(room)
        await(LabelingStep.SCAN_LABEL)
        vm.onScan(label("L-1"))
        vm.markExtra("Kreslo")
        vm.review()
        submitFails = true
        vm.submit()
        vm.state.first { it.error != null }

        // App killed: a brand-new ViewModel reads the draft back.
        val restored = newVm()
        val s = restored.state.value
        assertEquals(LabelingNotice.DraftRestored, s.notice)
        assertEquals("B-105", s.room?.id)
        assertEquals(1, s.extras.size)

        submitFails = false
        restored.review()
        restored.submit()
        restored.state.first { it.step == LabelingStep.DONE }
        val ids = submitted.map { Regex("\"clientId\":\"([^\"]+)\"").find(it)!!.groupValues[1] }
        assertEquals(ids[0], ids[1], "resend after restart is still idempotent")
        assertEquals(null, store.get("draft.initialLabeling.v1"), "draft removed after success")
    }

    @Test
    fun discardRoomDropsDraft() = runTest {
        vm.onScan(room)
        await(LabelingStep.SCAN_LABEL)
        vm.discardRoom()
        assertEquals(LabelingStep.SCAN_ROOM, vm.state.value.step)
        assertEquals(null, newVm().state.value.room)
    }

    @Test
    fun failedSendKeepsWorkAndRetryUsesSameClientId() = runTest {
        vm.onScan(room)
        await(LabelingStep.SCAN_LABEL)
        vm.onScan(label("L-1"))
        vm.markExtra("Kreslo")
        vm.review()

        submitFails = true
        vm.submit()
        val failed = vm.state.first { it.error != null }
        assertEquals(AppError.NoConnection, failed.error)
        assertEquals(LabelingStep.REVIEW, failed.step)
        assertEquals(1, failed.extras.size, "nothing lost")

        submitFails = false
        vm.submit()
        await(LabelingStep.DONE)
        val ids = submitted.map { Regex("\"clientId\":\"([^\"]+)\"").find(it)!!.groupValues[1] }
        assertEquals(ids[0], ids[1])
    }
}
