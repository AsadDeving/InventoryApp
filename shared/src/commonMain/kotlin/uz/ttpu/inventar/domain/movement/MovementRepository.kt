package uz.ttpu.inventar.domain.movement

/** FT-5.1/5.2: what the warehouse sends when issuing an item. */
data class IssueOrder(
    val clientId: String,
    val itemId: String,
    val roomId: String,
    val recipientId: String,
    val basis: IssueBasis,
)

/** FT-5.3: a one-time code was sent to [sentTo] (masked). */
data class OneTimeCode(val sentTo: String, val expiresInSeconds: Int)

/** K3.1 issue and acceptance; later K3.2 transfers. */
interface MovementRepository {
    suspend fun searchEmployees(query: String): Result<List<EmployeeSummary>>

    /** @return the new issue ID; the item becomes "Yo'lda". */
    suspend fun issue(order: IssueOrder): Result<String>
    suspend fun pendingAcceptances(): Result<List<PendingAcceptance>>
    suspend fun requestCode(issueId: String): Result<OneTimeCode>
    suspend fun confirm(issueId: String, code: String, clientId: String): Result<Unit>
    suspend fun reject(issueId: String, reason: String, clientId: String): Result<Unit>
}
