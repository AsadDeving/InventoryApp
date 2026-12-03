package uz.ttpu.inventar.domain.movement

/** FT-5.1/5.2: what the warehouse sends when issuing an item. */
data class IssueOrder(
    val clientId: String,
    val itemId: String,
    val roomId: String,
    val recipientId: String,
    val basis: IssueBasis,
)

/**
 * The two ways an item changes hands in M3, with their TZ rules:
 * - ISSUE (FT-5.1/5.2): warehouse → department; only from "Omborda"; needs a service letter or exception.
 * - TRANSFER (FT-6.1): room/person → room/person; only while "Foydalanishda"; the new MJSh confirms.
 *   Between departments both heads must approve (FT-6.2) — enforced by the server.
 */
enum class MovementKind {
    ISSUE,
    TRANSFER;

    fun allows(status: uz.ttpu.inventar.domain.item.AccountStatus): Boolean = when (this) {
        ISSUE -> status == uz.ttpu.inventar.domain.item.AccountStatus.IN_WAREHOUSE
        TRANSFER -> status == uz.ttpu.inventar.domain.item.AccountStatus.IN_USE
    }

    /** Issue needs a documented basis (FT-5.1); a transfer's reason is optional. */
    fun basisRequired(): Boolean = this == ISSUE
}

/** FT-6.1: move an item in use to another room and/or responsible person. */
data class TransferOrder(
    val clientId: String,
    val itemId: String,
    val roomId: String,
    val newResponsibleId: String,
    val reason: String?,
)

/** FT-5.3: a one-time code was sent to [sentTo] (masked). */
data class OneTimeCode(val sentTo: String, val expiresInSeconds: Int)

/** K3.1 issue and acceptance; later K3.2 transfers. */
interface MovementRepository {
    suspend fun searchEmployees(query: String): Result<List<EmployeeSummary>>

    /** @return the new issue ID; the item becomes "Yo'lda". */
    suspend fun issue(order: IssueOrder): Result<String>
    /** @return the new transfer ID; the new MJSh confirms it in their inbox. */
    suspend fun transfer(order: TransferOrder): Result<String>
    suspend fun pendingAcceptances(): Result<List<PendingAcceptance>>
    suspend fun requestCode(issueId: String): Result<OneTimeCode>
    suspend fun confirm(issueId: String, code: String, clientId: String): Result<Unit>
    suspend fun reject(issueId: String, reason: String, clientId: String): Result<Unit>
}
