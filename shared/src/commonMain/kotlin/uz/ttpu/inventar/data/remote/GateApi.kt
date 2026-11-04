package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.gate.ExitPermit
import uz.ttpu.inventar.domain.item.ItemSummary

@Serializable
data class GateCheckDto(val item: ItemSummary, val permit: ExitPermit? = null)

/** FT-6.5 gate check (draft OpenAPI, K3.5). The server records each check in the item history (FT-6.6). */
class GateApi(private val client: HttpClient) {
    suspend fun check(itemId: String): Result<GateCheckDto> = apiCall {
        client.get("api/v1/gate/items/${itemId.encodeURLPathPart()}").body()
    }
}
