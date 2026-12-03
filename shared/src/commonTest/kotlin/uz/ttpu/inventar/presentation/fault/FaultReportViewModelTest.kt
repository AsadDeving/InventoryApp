package uz.ttpu.inventar.presentation.fault

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.FakeTokenStore
import uz.ttpu.inventar.data.remote.FaultApi
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.createHttpClient
import uz.ttpu.inventar.data.repository.FaultRepositoryImpl
import uz.ttpu.inventar.data.repository.ItemRepositoryImpl
import uz.ttpu.inventar.domain.fault.Urgency
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FaultReportViewModelTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private var status = "IN_USE"
    private val uploads = mutableListOf<OutgoingContent>()

    private val engine = MockEngine { request ->
        when {
            request.url.encodedPath.endsWith("/items/A1") -> respond(
                """{"id":"A1","name":"Proyektor","inventoryNumber":"TTPU-AV-9","category":"x","status":"$status","condition":"GOOD"}""",
                HttpStatusCode.OK, json,
            )
            request.url.encodedPath.endsWith("/faults") -> {
                uploads += request.body
                respond("""{"ticketId":"F-77","underWarranty":true,"supplierContact":"+998 71 200 00 00"}""", HttpStatusCode.OK, json)
            }
            else -> respond("", HttpStatusCode.NotFound)
        }
    }
    private val client = createHttpClient(engine, ApiConfig("https://test.local/", "t"), FakeTokenStore(AuthTokens("a", "r"))) {}
    private val vm by lazy { FaultReportViewModel(ItemRepositoryImpl(ItemApi(client)), FaultRepositoryImpl(FaultApi(client))) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun reportWithPhotoOpensTicketAndShowsWarranty() = runTest {
        vm.start("A1")
        vm.state.first { it.step == FaultStep.FORM && it.item != null }
        vm.onDescriptionChanged("ok")
        assertFalse(vm.state.value.canSend, "description too short")
        vm.onDescriptionChanged("Lampa yonmayapti")
        vm.onUrgencyChanged(Urgency.HIGH)
        vm.onPhoto(byteArrayOf(1, 2, 3))
        vm.send()

        val done = vm.state.first { it.step == FaultStep.DONE }
        assertEquals("F-77", done.receipt?.ticketId)
        assertTrue(done.receipt!!.underWarranty, "FT-7.3 warranty shown")
        assertTrue(uploads.single().contentType.toString().startsWith("multipart/form-data"))
    }

    @Test
    fun writtenOffItemCannotBeReported() = runTest {
        status = "WRITTEN_OFF"
        vm.start("A1")
        val s = vm.state.first { it.item != null }
        vm.onDescriptionChanged("Lampa yonmayapti")
        assertTrue(s.writtenOff)
        assertFalse(vm.state.value.canSend)
    }
}
