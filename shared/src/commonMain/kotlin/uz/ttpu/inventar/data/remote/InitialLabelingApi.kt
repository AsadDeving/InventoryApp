package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.labeling.ExpectedItem
import uz.ttpu.inventar.domain.labeling.RoomInfo

@Serializable
data class RoomExpectedDto(val room: RoomInfo, val items: List<ExpectedItem>)

@Serializable
data class LabelLinkDto(val labelId: String, val itemId: String)

@Serializable
data class ExtraObjectDto(val labelId: String, val description: String)

/** FT-1.5: one finished room. Sent once; [clientId] makes a resend harmless. */
@Serializable
data class InitialLabelingResultDto(
    val clientId: String,
    val links: List<LabelLinkDto>,
    val extras: List<ExtraObjectDto>,
    val missingItemIds: List<String>,
)

@Serializable
data class InitialLabelingAcceptedDto(val linked: Int, val extras: Int, val missing: Int)

/** Initial labeling endpoints from api/openapi.yaml (draft, K2.4). */
class InitialLabelingApi(private val client: HttpClient) {

    suspend fun expected(roomId: String): Result<RoomExpectedDto> = apiCall {
        client.get("api/v1/rooms/${roomId.encodeURLPathPart()}/expected-items").body()
    }

    suspend fun submit(roomId: String, result: InitialLabelingResultDto): Result<InitialLabelingAcceptedDto> = apiCall {
        client.post("api/v1/initial-labeling/rooms/${roomId.encodeURLPathPart()}") { setBody(result) }.body()
    }
}
