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
data class LabelVerificationDto(
    val scannedCode: String,
    /** Idempotency key: resending the same verification never creates a second record (TZ §7.2). */
    val clientId: String,
)

@Serializable
data class LabelVerifiedDto(val itemId: String, val labeledAt: String)

/** Labeling endpoints from api/openapi.yaml (draft, K2.3). */
class LabelApi(private val client: HttpClient) {

    /** Items whose label is printed but not yet confirmed by a scan. */
    suspend fun queue(): Result<List<ItemSummary>> = apiCall {
        client.get("api/v1/labeling/queue").body()
    }

    suspend fun verify(itemId: String, body: LabelVerificationDto): Result<LabelVerifiedDto> = apiCall {
        client.post("api/v1/items/${itemId.encodeURLPathPart()}/label-verification") { setBody(body) }.body()
    }
}
