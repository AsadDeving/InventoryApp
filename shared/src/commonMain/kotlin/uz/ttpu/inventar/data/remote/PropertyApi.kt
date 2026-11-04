package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.item.ItemSummary

@Serializable
data class ApprovalDto(
    val id: String,
    /** Kept as a string: unknown values map to OTHER instead of failing the whole list. */
    val type: String,
    val title: String,
    val item: ItemSummary? = null,
    val requestedBy: String,
    val requestedAt: String,
    val note: String? = null,
)

@Serializable
data class ApprovalDecisionDto(val clientId: String, val reason: String? = null)

/** K3.4 endpoints (draft OpenAPI): my items and the approval inbox. */
class PropertyApi(private val client: HttpClient) {
    /** FT-14.1 */
    suspend fun myItems(): Result<List<ItemSummary>> = apiCall { client.get("api/v1/me/items").body() }

    /** FT-14.2 */
    suspend fun approvals(): Result<List<ApprovalDto>> = apiCall { client.get("api/v1/approvals").body() }

    suspend fun approve(id: String, body: ApprovalDecisionDto): Result<Unit> = apiCall {
        client.post("api/v1/approvals/${id.encodeURLPathPart()}/approve") { setBody(body) }.let { }
    }

    suspend fun reject(id: String, body: ApprovalDecisionDto): Result<Unit> = apiCall {
        client.post("api/v1/approvals/${id.encodeURLPathPart()}/reject") { setBody(body) }.let { }
    }
}
