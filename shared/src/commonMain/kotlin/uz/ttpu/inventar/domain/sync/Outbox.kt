package uz.ttpu.inventar.domain.sync

import kotlinx.coroutines.flow.Flow

/** Kinds of offline writes. The string goes to the server as the operation type. */
enum class OutboxType(val wire: String) {
    COUNT_RESULT("count.result"),
    ROOM_FINISHED("count.roomFinished"),
    CONFLICT_RESOLUTION("count.conflictResolution"),
    LABEL_REPRINT("label.reprint"),
}

/** FT-9.7: the server refused a write because someone else recorded something different. */
data class SyncConflict(
    val clientId: String,
    val type: String,
    /** Human-readable explanation from the server (already localized). */
    val message: String?,
    /** Our payload, for showing what we sent. */
    val payload: String,
)

/**
 * K4.3 outbox (FT-14.5): every offline write waits here in order with its client UUID
 * (the backend's idempotency key) until the server accepts it.
 */
interface OutboxRepository {
    /** "N waiting to send" badge. */
    fun pendingCount(): Flow<Long>
    fun conflicts(): Flow<List<SyncConflict>>

    /** Queue a write. A newer write with the same [dedupeKey] replaces an unsent older one. */
    suspend fun enqueue(type: OutboxType, dedupeKey: String, payloadJson: String): String

    /** Chair's decision on a conflict: keep the member's value or accept the server's (FT-9.7). */
    suspend fun resolve(clientId: String, keepMine: Boolean)
}

/** Result of one upload pass. */
data class SyncReport(val sent: Int, val conflicts: Int, val rejected: Int, val remaining: Long)

/** K4.3: uploads the outbox. Implemented in data; triggered by connectivity, app start and WorkManager. */
interface SyncRepository {
    suspend fun syncNow(): Result<SyncReport>
}
