package uz.ttpu.inventar.data.remote.dto

import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.item.AccountStatus

@Serializable
internal enum class BackendAssetState(val status: AccountStatus) {
    OMBORDA(AccountStatus.IN_WAREHOUSE),
    YOLDA(AccountStatus.IN_TRANSIT),
    FOYDALANISHDA(AccountStatus.IN_USE),
    VAQTINCHA_TASHQARIDA(AccountStatus.TEMPORARILY_OUTSIDE),
    TAMIRDA(AccountStatus.IN_REPAIR),
    QIDIRUVDA(AccountStatus.SEARCHING),
    HISOBDAN_CHIQARISHGA_TAVSIYA_ETILGAN(AccountStatus.WRITE_OFF_RECOMMENDED),
    HISOBDAN_CHIQARILGAN(AccountStatus.WRITTEN_OFF),
}

@Serializable
internal data class BackendAssetDto(
    val id: String,
    val inventoryNumber: String,
    val name: String,
    val state: BackendAssetState,
    val serialNumber: String? = null,
    val qrCode: String? = null,
    val categoryId: String? = null,
    val buildingId: String? = null,
    val roomId: String? = null,
    val departmentId: String? = null,
    val custodianEmployeeId: String? = null,
    val warrantyExpiresAt: String? = null,
    val purchasePrice: Double? = null,
    val residualValue: Double? = null,
)

@Serializable
internal data class BackendAssetSearchResultDto(val items: List<BackendAssetDto>, val totalPages: Int = 1)

@Serializable
internal data class BackendAssetHistoryDto(
    val toState: BackendAssetState,
    val event: String,
    val transitionedAt: String,
)

@Serializable
internal data class BackendReferenceDto(val name: String? = null, val roomNumber: String? = null)

@Serializable
internal data class BackendEmployeeNameDto(
    val firstName: String? = null,
    val lastName: String? = null,
    val middleName: String? = null,
)
