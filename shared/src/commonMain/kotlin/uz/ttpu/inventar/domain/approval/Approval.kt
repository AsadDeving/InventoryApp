package uz.ttpu.inventar.domain.approval

import uz.ttpu.inventar.domain.item.ItemSummary

/**
 * FT-14.2: every approval request the user must decide on, in one list.
 * Types come from the workflows that need a second person's yes (TZ §5.6–5.9).
 * Unknown types from a newer backend become [OTHER] so old app versions still show them.
 */
enum class ApprovalType {
    /** FT-6.2: transfer between departments needs both department heads. */
    TRANSFER_DEPARTMENT,

    /** FT-6.3: warehouse manager accepts an item returned to the warehouse. */
    RETURN_TO_WAREHOUSE,

    /** FT-6.5: exit permit (purpose + return date). */
    EXIT_PERMIT,

    /** FT-11.x: write-off application. */
    WRITE_OFF,

    /** FT-5.1: service letter on the approval route. */
    SERVICE_LETTER,

    /** FT-7.7 (K5.3): an item came back from repair; the MJSh confirms it is back in use. */
    REPAIR_RETURN,
    OTHER,
    ;

    companion object {
        fun parse(raw: String): ApprovalType = entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

data class Approval(
    val id: String,
    val type: ApprovalType,
    val title: String,
    val item: ItemSummary?,
    val requestedBy: String,
    /** ISO date-time. */
    val requestedAt: String,
    val note: String?,
)

/** K3.4 approval inbox. Approve is one tap (FT-14.2); reject needs a reason, like acceptances (FT-5.4). */
interface ApprovalRepository {
    suspend fun pending(): Result<List<Approval>>
    suspend fun approve(id: String, clientId: String): Result<Unit>
    suspend fun reject(id: String, reason: String, clientId: String): Result<Unit>
}
