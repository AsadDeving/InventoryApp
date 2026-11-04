package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import uz.ttpu.inventar.domain.item.AccountStatus

@Serializable
data class SessionDto(
    val id: String,
    val name: String,
    val startsOn: String,
    val endsOn: String,
    val isChair: Boolean = false,
)

@Serializable
data class PackageRoomDto(val id: String, val name: String, val building: String? = null)

@Serializable
data class PackageItemDto(
    val itemId: String,
    val roomId: String,
    val name: String,
    val inventoryNumber: String,
    val serialNumber: String? = null,
    val status: AccountStatus,
)

/** FT-9.5: everything a member needs to count offline. */
@Serializable
data class SessionPackageDto(val session: SessionDto, val rooms: List<PackageRoomDto>, val items: List<PackageItemDto>)

@Serializable
data class SyncOperationDto(val clientId: String, val type: String, val payload: JsonElement)

@Serializable
data class SyncBatchDto(val operations: List<SyncOperationDto>)

@Serializable
enum class SyncStatusDto { ACCEPTED, DUPLICATE, CONFLICT, REJECTED }

@Serializable
data class SyncResultDto(val clientId: String, val status: SyncStatusDto, val message: String? = null)

@Serializable
data class SyncBatchResultDto(val results: List<SyncResultDto>)

/** K4.1/K4.3 endpoints (draft OpenAPI). */
class CountingApi(private val client: HttpClient) {
    suspend fun sessions(): Result<List<SessionDto>> = apiCall { client.get("api/v1/counting/sessions").body() }

    suspend fun sessionPackage(id: String): Result<SessionPackageDto> = apiCall {
        client.get("api/v1/counting/sessions/${id.encodeURLPathPart()}/package").body()
    }

    /** FT-9.7: ordered batch; each operation is idempotent on its clientId. */
    suspend fun syncBatch(batch: SyncBatchDto): Result<SyncBatchResultDto> = apiCall {
        client.post("api/v1/sync/batch") { setBody(batch) }.body()
    }
}
