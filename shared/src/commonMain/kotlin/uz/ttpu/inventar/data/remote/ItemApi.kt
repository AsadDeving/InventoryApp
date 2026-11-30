package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import uz.ttpu.inventar.domain.item.HistoryEntry
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.item.PublicItem

/** Item endpoints from api/openapi.yaml (draft). The wire format equals the domain models for now. */
class ItemApi(private val client: HttpClient) {

    suspend fun card(id: String): Result<ItemCard> = apiCall {
        client.get("api/v1/items/${id.encodeURLPathPart()}").body()
    }

    /** Public unauthenticated asset summary (Figma 16:1364, FT-8.7). */
    suspend fun publicCard(id: String): Result<PublicItem> = apiCall {
        client.get("api/v1/public/items/${id.encodeURLPathPart()}").body()
    }

    suspend fun history(id: String): Result<List<HistoryEntry>> = apiCall {
        client.get("api/v1/items/${id.encodeURLPathPart()}/history").body()
    }

    /** FT-9.6: lookup by inventory or serial number. */
    suspend fun findByNumber(number: String): Result<List<ItemSummary>> = apiCall {
        client.get("api/v1/items") { parameter("number", number) }.body()
    }
}
