package uz.ttpu.inventar.data.remote

import io.ktor.http.HttpHeaders
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.data.repository.BackendPropertyRepository
import uz.ttpu.inventar.data.repository.ItemRepositoryImpl
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.testing.FakeBackend
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackendItemApiTest {
    private val qrId = "01ABCD23EF"
    private val itemId = "00000000-0000-0000-0000-000000000201"
    private val publicCard = """{"qrId":"$qrId","name":"Microscope","inventoryNumber":"INV-123",
        "ownershipLabel":"TTPU Property","contactPhone":"+998 71 246-70-82"}"""

    @Test
    fun publicCardUsesBackendQrIdAndDoesNotSendBearer() = runTest {
        val mock = MockHttp { _, _ -> json(publicCard) }
        val item = ItemApi(mock.client, useBackendApi = true).publicCard(qrId).getOrThrow()
        assertEquals(listOf("GET a/$qrId"), mock.paths)
        assertNull(mock.requests.single().headers[HttpHeaders.Authorization])
        assertEquals(qrId, item.id)
        assertEquals("INV-123", item.inventoryNumber)
        assertEquals("TTPU Property", item.ownershipLabel)
        assertNull(item.category)
    }

    @Test
    fun scannedQrResolvesAuthenticatedCardAndUsesAssetUuidForHistory() = runTest {
        val mock = MockHttp { path, request ->
            when (path) {
                "a/$qrId" -> json(publicCard)
                "assets/search" -> {
                    assertEquals("Bearer a", request.headers[HttpHeaders.Authorization])
                    assertEquals("INV-123", request.url.parameters["inventoryNumber"])
                    json("""{"items":[{"id":"$itemId","name":"Microscope","inventoryNumber":"INV-123",
                        "qrCode":"$qrId","state":"FOYDALANISHDA","purchasePrice":12000000.00}]}""")
                }
                "assets/$itemId/history" -> json(
                    """[{"event":"PUT_INTO_USE","toState":"FOYDALANISHDA","transitionedAt":"2026-11-03T10:15:00+05:00"}]""",
                )
                else -> error("Unexpected endpoint $path")
            }
        }
        val repository = ItemRepositoryImpl(ItemApi(mock.client, useBackendApi = true))
        val loaded = repository.load(qrId).getOrThrow()
        assertEquals(listOf("GET a/$qrId", "GET assets/search", "GET assets/$itemId/history"), mock.paths)
        assertEquals(itemId, loaded.card.id)
        assertEquals(AccountStatus.IN_USE, loaded.card.status)
        assertEquals(12_000_000L, loaded.card.initialValue)
        assertNull(loaded.card.condition)
        assertEquals(AccountStatus.IN_USE, loaded.history.single().resultingStatus)
    }

    @Test
    fun myPropertyReadsAllPagesForTheSignedInEmployee() = runTest {
        val session = FakeBackend(backgroundScope, useBackendApi = true).session
        session.login("jkarimov", "secret", "012345").getOrThrow()
        val mock = MockHttp { path, request ->
            assertEquals("assets/search", path)
            assertEquals("employee-1", request.url.parameters["custodianEmployeeId"])
            val page = request.url.parameters["page"]
            json("""{"items":[{"id":"asset-$page","name":"Microscope $page","inventoryNumber":"INV-$page",
                "state":"FOYDALANISHDA"}],"totalPages":2}""")
        }
        val property = BackendPropertyRepository(ItemApi(mock.client, useBackendApi = true), session)

        assertEquals(listOf("asset-0", "asset-1"), property.myItems().getOrThrow().map { it.id })
        assertEquals(listOf("0", "1"), mock.requests.map { it.url.parameters["page"] })
    }
}
