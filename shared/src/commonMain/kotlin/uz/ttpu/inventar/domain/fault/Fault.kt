package uz.ttpu.inventar.domain.fault

/** FT-7.1 urgency chosen by the reporter. */
enum class Urgency { LOW, NORMAL, HIGH }

/** FT-7.1: any user reports a fault on a scanned item. */
class FaultReport(
    val clientId: String,
    val itemId: String,
    val description: String,
    val urgency: Urgency,
    /** JPEG bytes, optional. */
    val photo: ByteArray?,
) {
    companion object {
        const val MIN_DESCRIPTION = 5

        fun isValidDescription(text: String) = text.trim().length >= MIN_DESCRIPTION
    }
}

/** FT-7.2 / FT-7.3: the ticket that was opened, and whether the item is still under warranty. */
data class FaultReceipt(
    val ticketId: String,
    val underWarranty: Boolean,
    val supplierContact: String?,
)

/** K3.3 fault reports. Implemented in the data layer. */
interface FaultRepository {
    suspend fun report(report: FaultReport): Result<FaultReceipt>
}
