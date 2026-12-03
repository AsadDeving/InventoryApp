package uz.ttpu.inventar.domain.movement

import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.labeling.RoomInfo

@Serializable
data class EmployeeSummary(
    val id: String,
    val fullName: String,
    val department: String? = null,
    val position: String? = null,
)

/**
 * FT-5.1: an item is issued on the basis of an approved service letter (xizmat xati).
 * In exceptional cases it is issued with a manager's permission, and that is recorded separately.
 */
@Serializable
data class IssueBasis(
    val serviceLetterNumber: String? = null,
    val exceptionNote: String? = null,
) {
    val isValid: Boolean
        get() = !serviceLetterNumber.isNullOrBlank() || (exceptionNote?.trim()?.length ?: 0) >= MIN_NOTE

    companion object {
        const val MIN_NOTE = 5
    }
}

/** A pending "please confirm you received this" for the current user (FT-5.3, FT-14.2). */
@Serializable
data class PendingAcceptance(
    val issueId: String,
    val item: ItemSummary,
    val room: RoomInfo,
    val fromName: String,
    /** ISO date-time */
    val issuedAt: String,
    /** Issue from the warehouse or a transfer from a colleague; both are confirmed the same way. */
    val kind: MovementKind = MovementKind.ISSUE,
)
