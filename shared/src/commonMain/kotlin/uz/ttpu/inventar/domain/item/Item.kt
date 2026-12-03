package uz.ttpu.inventar.domain.item

import kotlinx.serialization.Serializable

/** TZ §6.3: an item is always in exactly one of these 8 account states; only documents change it. */
@Serializable
enum class AccountStatus {
    IN_WAREHOUSE, // Omborda
    IN_TRANSIT, // Yo'lda — issued, waiting for the recipient's confirmation (FT-5.3)
    IN_USE, // Foydalanishda
    TEMPORARILY_OUTSIDE, // Vaqtincha tashqarida — with an exit permit (FT-6.5)
    IN_REPAIR, // Ta'mirda
    SEARCHING, // Qidiruvda — not found during counting (FT-9.10)
    WRITE_OFF_RECOMMENDED, // Hisobdan chiqarishga tavsiya etilgan
    WRITTEN_OFF, // Hisobdan chiqarilgan — final, archived (FT-11.6)
}

/** TZ §6.2 / FT-9.5: technical condition, set during counting. */
@Serializable
enum class TechCondition { GOOD, NEEDS_REPAIR, UNUSABLE }

@Serializable
data class ItemSummary(
    val id: String,
    val name: String,
    val inventoryNumber: String,
    val serialNumber: String? = null,
    val status: AccountStatus,
    val roomName: String? = null,
)

/** The electronic item card (TZ §6.2). Value fields are null when the user's role may not see them (FT-8.7). */
@Serializable
data class ItemCard(
    val id: String,
    val name: String,
    val inventoryNumber: String,
    val category: String?,
    val model: String? = null,
    val manufacturer: String? = null,
    val serialNumber: String? = null,
    val status: AccountStatus,
    val condition: TechCondition?,
    val building: String? = null,
    val roomName: String? = null,
    val department: String? = null,
    val responsiblePerson: String? = null,
    /** ISO date `YYYY-MM-DD`. */
    val purchaseDate: String? = null,
    val warrantyUntil: String? = null,
    /** so'm */
    val initialValue: Long? = null,
    val residualValue: Long? = null,
)

@Serializable
enum class HistoryType { RECEIPT, ISSUE, TRANSFER, RETURN, REPAIR, COUNT, VALUE, LABEL, OTHER }

@Serializable
data class HistoryEntry(
    /** ISO date-time. */
    val date: String,
    val type: HistoryType = HistoryType.OTHER,
    val title: String,
    val actor: String? = null,
    val resultingStatus: AccountStatus? = null,
)
