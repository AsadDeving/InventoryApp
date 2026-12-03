package uz.ttpu.inventar.presentation.item

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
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
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.data.repository.ItemRepositoryImpl
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.data.remote.FakeTokenStore
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.createHttpClient
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ItemCardViewModelTest {

    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val problem = headersOf(HttpHeaders.ContentType, "application/problem+json")
    private val card = """{"id":"A1","name":"Monitor Dell P2422H","inventoryNumber":"TTPU-AV-004311","category":"Orgtexnika",
        "status":"IN_USE","condition":"GOOD","roomName":"105-xona","responsiblePerson":"Jasur Karimov","residualValue":2160000}"""
    private val history = """[{"date":"2026-11-03T10:15:00+05:00","type":"ISSUE","title":"Ombordan berildi","actor":"Dilnoza Yusupova"}]"""

    private var offline = false
    private var historyFails = false
    private var searchResult = "[]"
    private val paths = mutableListOf<String>()

    private val engine = MockEngine { request ->
        val path = request.url.encodedPath
        paths += path + (request.url.parameters["number"]?.let { "?number=$it" } ?: "")
        if (offline) throw IOException("offline")
        when {
            path.endsWith("/items/A1") -> respond(card, HttpStatusCode.OK, json)
            path.endsWith("/items/A1/history") ->
                if (historyFails) respond("", HttpStatusCode.InternalServerError) else respond(history, HttpStatusCode.OK, json)
            path.endsWith("/items") -> respond(searchResult, HttpStatusCode.OK, json)
            else -> respond("""{"status":404,"title":"x","code":"NOT_FOUND"}""", HttpStatusCode.NotFound, problem)
        }
    }
    private val client = createHttpClient(engine, ApiConfig("https://test.local/", "t"), FakeTokenStore(AuthTokens("a", "r"))) {}
    private val vm by lazy { ItemCardViewModel(ItemRepositoryImpl(ItemApi(client))) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun openAndWait(target: ScanTarget): ItemCardUiState {
        vm.open(target)
        return vm.state.first { it !is ItemCardUiState.Loading }
    }

    @Test
    fun scannedItemOpensCardWithHistory() = runTest {
        val state = assertIs<ItemCardUiState.Loaded>(openAndWait(ScanTarget.Item("A1")))
        assertEquals("Monitor Dell P2422H", state.card.name)
        assertEquals(AccountStatus.IN_USE, state.card.status)
        assertEquals("Ombordan berildi", state.history.single().title)
        assertEquals(false, state.fromCache)
    }

    @Test
    fun historyFailureStillShowsCard() = runTest {
        historyFails = true
        val state = assertIs<ItemCardUiState.Loaded>(openAndWait(ScanTarget.Item("A1")))
        assertTrue(state.history.isEmpty())
    }

    @Test
    fun lastViewedCardOpensOfflineFromCache() = runTest {
        openAndWait(ScanTarget.Item("A1"))
        offline = true
        val state = assertIs<ItemCardUiState.Loaded>(openAndWait(ScanTarget.Item("A1")))
        assertTrue(state.fromCache)
    }

    @Test
    fun offlineWithoutCacheShowsNoConnection() = runTest {
        offline = true
        assertEquals(ItemCardUiState.Error(AppError.NoConnection, ScanTarget.Item("A1")), openAndWait(ScanTarget.Item("A1")))
    }

    @Test
    fun unknownIdIsNotFound() = runTest {
        assertEquals(ItemCardUiState.NotFound("ZZ"), openAndWait(ScanTarget.Item("ZZ")))
    }

    @Test
    fun typedNumberWithOneMatchOpensThatCard() = runTest {
        searchResult = """[{"id":"A1","name":"Monitor","inventoryNumber":"TTPU-AV-004311","status":"IN_USE"}]"""
        assertIs<ItemCardUiState.Loaded>(openAndWait(ScanTarget.InventoryNumber("TTPU-AV-004311")))
        assertTrue(paths.any { it.endsWith("/items?number=TTPU-AV-004311") })
    }

    @Test
    fun typedNumberWithSeveralMatchesAsksToChoose() = runTest {
        searchResult = """[{"id":"A1","name":"M1","inventoryNumber":"X","status":"IN_USE"},{"id":"A2","name":"M2","inventoryNumber":"X","status":"IN_REPAIR"}]"""
        assertEquals(2, assertIs<ItemCardUiState.Choose>(openAndWait(ScanTarget.InventoryNumber("X"))).matches.size)
    }

    @Test
    fun typedNumberWithoutMatchIsNotFound() = runTest {
        assertEquals(ItemCardUiState.NotFound("NOPE"), openAndWait(ScanTarget.InventoryNumber("NOPE")))
    }
}
