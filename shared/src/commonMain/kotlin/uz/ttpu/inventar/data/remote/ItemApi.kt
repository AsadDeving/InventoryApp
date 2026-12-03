package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.data.remote.dto.BackendAssetDto
import uz.ttpu.inventar.data.remote.dto.BackendAssetHistoryDto
import uz.ttpu.inventar.data.remote.dto.BackendAssetSearchResultDto
import uz.ttpu.inventar.data.remote.dto.BackendEmployeeNameDto
import uz.ttpu.inventar.data.remote.dto.BackendReferenceDto
import uz.ttpu.inventar.domain.item.HistoryEntry
import uz.ttpu.inventar.domain.item.HistoryType
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.item.PublicItem
import kotlin.math.roundToLong
import kotlin.uuid.Uuid

class ItemApi(private val client: HttpClient, private val useBackendApi: Boolean = false) {

    suspend fun card(id: String): Result<ItemCard> = apiCall {
        if (useBackendApi) backendAsset(id).toCard()
        else client.get("api/v1/items/${id.encodeURLPathPart()}").body()
    }

    /** Public unauthenticated asset summary (Figma 16:1364, FT-8.7). */
    suspend fun publicCard(id: String): Result<PublicItem> = apiCall {
        val encodedId = id.encodeURLPathPart()
        if (useBackendApi) {
            val item = client.get("api/v1/a/$encodedId") { withoutBearerAuth() }.body<PublicItemCardDto>()
            PublicItem(
                id = item.qrId,
                inventoryNumber = item.inventoryNumber,
                name = item.name,
                contactPhone = item.contactPhone?.takeIf(String::isNotBlank) ?: PublicItem.DEFAULT_SUPPORT_PHONE,
                ownershipLabel = item.ownershipLabel,
            )
        } else {
            client.get("api/v1/public/items/$encodedId") { withoutBearerAuth() }.body()
        }
    }

    suspend fun history(id: String): Result<List<HistoryEntry>> = apiCall {
        val encodedId = id.encodeURLPathPart()
        if (useBackendApi) {
            client.get("api/v1/assets/$encodedId/history").body<List<BackendAssetHistoryDto>>().map { it.toDomain() }
        } else {
            client.get("api/v1/items/$encodedId/history").body()
        }
    }

    /** FT-9.6: lookup by inventory or serial number. */
    suspend fun findByNumber(number: String): Result<List<ItemSummary>> = apiCall {
        if (useBackendApi) {
            coroutineScope {
                val inventory = async { searchAssets("inventoryNumber", number) }
                val serial = async { searchAssets("serial", number) }
                (inventory.await() + serial.await()).distinctBy { it.id }.map { it.toSummary() }
            }
        } else {
            client.get("api/v1/items") { parameter("number", number) }.body()
        }
    }

    private suspend fun backendAsset(id: String): BackendAssetDto {
        Uuid.parseOrNull(id)?.let { uuid -> return client.get("api/v1/assets/$uuid").body() }

        // The label contains a public QR ID. The authenticated asset endpoint takes an item UUID.
        val publicItem = publicCard(id).getOrThrow()
        val matches = searchAssets("inventoryNumber", publicItem.inventoryNumber)
            .filter { it.inventoryNumber == publicItem.inventoryNumber }
        return matches.singleOrNull { item ->
            item.qrCode?.substringBefore('?')?.trimEnd('/')?.substringAfterLast('/') == publicItem.id
        } ?: matches.singleOrNull()?.takeIf { it.qrCode.isNullOrBlank() }
            ?: throw AppException(AppError.NotFound)
    }

    internal suspend fun itemsForCustodian(employeeId: String): Result<List<ItemSummary>> = apiCall {
        searchAssets("custodianEmployeeId", employeeId).distinctBy { it.id }.map { it.toSummary() }
    }

    private suspend fun searchAssets(field: String, value: String): List<BackendAssetDto> {
        val assets = mutableListOf<BackendAssetDto>()
        var page = 0
        do {
            val result = client.get("api/v1/assets/search") {
                parameter(field, value)
                parameter("page", page)
                parameter("size", 200)
            }.body<BackendAssetSearchResultDto>()
            assets.addAll(result.items)
            page++
        } while (result.items.isNotEmpty() && page < result.totalPages)
        return assets
    }

    private suspend fun BackendAssetDto.toCard(): ItemCard = coroutineScope {
        val category = async { referenceName("categories", categoryId) }
        val building = async { referenceName("buildings", buildingId) }
        val room = async { referenceName("rooms", roomId) }
        val department = async { referenceName("departments", departmentId) }
        val custodian = async { employeeName(custodianEmployeeId) }
        ItemCard(
            id = id,
            name = name,
            inventoryNumber = inventoryNumber,
            category = category.await(),
            serialNumber = serialNumber,
            status = state.status,
            condition = null,
            building = building.await(),
            roomName = room.await(),
            department = department.await(),
            responsiblePerson = custodian.await(),
            warrantyUntil = warrantyExpiresAt,
            initialValue = purchasePrice?.roundToLong(),
            residualValue = residualValue?.roundToLong(),
        )
    }

    // Reference lookups are optional. The current role may be allowed to read the asset only.
    private suspend fun referenceName(resource: String, id: String?): String? = id?.let {
        apiCall {
            val reference = client.get("api/v1/references/$resource/${id.encodeURLPathPart()}").body<BackendReferenceDto>()
            reference.name ?: reference.roomNumber
        }.getOrNull()
    }

    private suspend fun employeeName(id: String?): String? = id?.let {
        apiCall {
            val employee = client.get("api/v1/references/employees/${id.encodeURLPathPart()}").body<BackendEmployeeNameDto>()
            listOfNotNull(employee.lastName, employee.firstName, employee.middleName)
                .joinToString(" ").takeIf(String::isNotBlank)
        }.getOrNull()
    }
}

private fun BackendAssetDto.toSummary() = ItemSummary(id, name, inventoryNumber, serialNumber, state.status)

private fun BackendAssetHistoryDto.toDomain() = HistoryEntry(
    date = transitionedAt,
    type = when (event) {
        "DISPATCH", "PUT_INTO_USE" -> HistoryType.ISSUE
        "RETURN_TO_WAREHOUSE", "RETURN_FROM_OUTSIDE" -> HistoryType.RETURN
        "TAKE_OUTSIDE" -> HistoryType.TRANSFER
        "SEND_TO_REPAIR", "COMPLETE_REPAIR" -> HistoryType.REPAIR
        "MARK_MISSING", "FOUND_IN_USE" -> HistoryType.COUNT
        else -> HistoryType.OTHER
    },
    title = "",
    resultingStatus = toState.status,
)

@Serializable
private data class PublicItemCardDto(
    val qrId: String,
    val inventoryNumber: String,
    val name: String,
    val ownershipLabel: String? = null,
    val contactPhone: String? = null,
)
