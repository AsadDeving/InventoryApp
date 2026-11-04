package uz.ttpu.inventar.data.repository

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.data.remote.SyncBatchDto
import uz.ttpu.inventar.data.remote.SyncOperationDto
import uz.ttpu.inventar.data.remote.SyncStatusDto
import uz.ttpu.inventar.data.remote.apiCall
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.sync.ConflictOption
import uz.ttpu.inventar.domain.sync.ConflictRepository
import uz.ttpu.inventar.domain.sync.SessionConflict
import uz.ttpu.inventar.domain.sync.SyncReport
import uz.ttpu.inventar.domain.sync.SyncRepository

/**
 * K4.3 uploader (FT-9.7, FT-14.5). Sends the outbox **in order**, in batches, each row with its
 * client UUID. Per row the server answers:
 * - ACCEPTED / DUPLICATE (already applied earlier: idempotency) → row removed;
 * - CONFLICT → also delivered: the server keeps both versions for the chair → row removed, counted;
 * - REJECTED → row kept as REJECTED with the server's message; the user retries or discards.
 * A network failure stops the pass; nothing is lost and the next trigger continues from the same row.
 * A mutex makes sure two triggers (connectivity + WorkManager) never upload the same rows twice at once.
 */
class SyncRepositoryImpl(
    private val api: CountingApi,
    private val local: LocalDatabase,
    private val batchSize: Long = 50,
) : SyncRepository {
    private val mutex = Mutex()
    private val q get() = local.queries

    override suspend fun syncNow(): Result<SyncReport> = mutex.withLock {
        withContext(Dispatchers.Default) {
            var sent = 0
            var conflicts = 0
            var rejected = 0
            while (true) {
                val rows = q.pendingBatch(batchSize).executeAsList()
                if (rows.isEmpty()) break
                val batch = SyncBatchDto(rows.map { SyncOperationDto(it.clientId, it.type, Json.parseToJsonElement(it.payload)) })
                val response = api.syncBatch(batch).getOrElse { e ->
                    rows.forEach { q.markFailedAttempt(e.message?.take(200), it.clientId) }
                    Napier.i("Sync paused: ${e.message}", tag = "Sync")
                    return@withContext Result.failure(e)
                }
                val answered = response.results.associateBy { it.clientId }
                local.db.transaction {
                    rows.forEach { row ->
                        val r = answered[row.clientId]
                        when (r?.status) {
                            SyncStatusDto.ACCEPTED, SyncStatusDto.DUPLICATE -> { q.removeSent(row.clientId); sent++ }
                            SyncStatusDto.CONFLICT -> { q.removeSent(row.clientId); conflicts++ }
                            SyncStatusDto.REJECTED -> { q.markState("REJECTED", r.message, row.clientId); rejected++ }
                            // Not answered: keep it and stop after this batch, so order is preserved.
                            null -> q.markFailedAttempt("no answer", row.clientId)
                        }
                    }
                }
                if (rows.any { answered[it.clientId] == null }) break
            }
            Result.success(SyncReport(sent, conflicts, rejected, q.pendingCount().executeAsOne()))
        }
    }
}

@Serializable
data class ConflictOptionDto(val id: String, val memberName: String, val roomName: String, val condition: TechCondition, val scannedAt: String)

@Serializable
data class SessionConflictDto(val id: String, val itemId: String, val itemName: String, val inventoryNumber: String? = null, val options: List<ConflictOptionDto>)

@Serializable
data class ResolveConflictDto(val optionId: String, val clientId: String)

/** FT-9.7 chair endpoints (online). */
class ConflictRepositoryImpl(private val client: HttpClient) : ConflictRepository {
    override suspend fun list(sessionId: String): Result<List<SessionConflict>> = apiCall<List<SessionConflictDto>> {
        client.get("api/v1/counting/sessions/${sessionId.encodeURLPathPart()}/conflicts").body()
    }.map { list ->
        list.map { c -> SessionConflict(c.id, c.itemId, c.itemName, c.inventoryNumber, c.options.map { ConflictOption(it.id, it.memberName, it.roomName, it.condition, it.scannedAt) }) }
    }

    override suspend fun resolve(conflictId: String, optionId: String, clientId: String): Result<Unit> = apiCall {
        client.post("api/v1/counting/conflicts/${conflictId.encodeURLPathPart()}/resolve") { setBody(ResolveConflictDto(optionId, clientId)) }.let { }
    }
}
