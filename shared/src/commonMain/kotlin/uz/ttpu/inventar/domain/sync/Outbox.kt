package uz.ttpu.inventar.domain.sync

import kotlinx.coroutines.flow.Flow
import uz.ttpu.inventar.domain.item.TechCondition

/** Kinds of offline writes. The string goes to the server as the operation type. */
enum class OutboxType(val wire: String) {
    COUNT_RESULT("count.result"),
    ROOM_FINISHED("count.roomFinished"),
    LABEL_REPRINT("label.reprint"),
}

/** A write the server refused (validation, rights). The user retries it or discards it. */
data class RejectedWrite(
    val clientId: String,
    val type: String,
    /** Server's explanation (already localized). */
    val message: String?,
    val payload: String,
)

/**
 * K4.3 outbox (FT-14.5): every offline write waits here in order with its client UUID
 * (the backend's idempotency key) until the server accepts it.
 */
interface OutboxRepository {
    /** "N waiting to send" badge. */
    fun pendingCount(): Flow<Long>
    fun rejected(): Flow<List<RejectedWrite>>

    /** Queue a write. A newer write with the same [dedupeKey] replaces an unsent older one. */
    suspend fun enqueue(type: OutboxType, dedupeKey: String, payloadJson: String): String
    suspend fun retry(clientId: String)
    suspend fun discard(clientId: String)
}

/** Result of one upload pass. */
data class SyncReport(
    val sent: Int,
    /** FT-9.7: delivered, but someone else recorded the same item differently; the chair decides. */
    val conflicts: Int,
    val rejected: Int,
    val remaining: Long,
)

/** K4.3: uploads the outbox. Implemented in data; triggered by connectivity, app start and WorkManager. */
interface SyncRepository {
    suspend fun syncNow(): Result<SyncReport>
}

/** FT-9.7: one item recorded differently by two members; the commission chair picks the right version. */
data class SessionConflict(
    val id: String,
    val itemId: String,
    val itemName: String,
    val inventoryNumber: String?,
    val options: List<ConflictOption>,
)

data class ConflictOption(
    val id: String,
    val memberName: String,
    val roomName: String,
    val condition: TechCondition,
    /** ISO date-time. */
    val scannedAt: String,
)

/** Chair-only, online: the server holds conflicts from every member's phone. */
interface ConflictRepository {
    suspend fun list(sessionId: String): Result<List<SessionConflict>>
    suspend fun resolve(conflictId: String, optionId: String, clientId: String): Result<Unit>
}
