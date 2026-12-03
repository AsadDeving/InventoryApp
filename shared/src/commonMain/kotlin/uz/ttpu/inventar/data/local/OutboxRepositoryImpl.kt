package uz.ttpu.inventar.data.local

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uz.ttpu.inventar.domain.sync.OutboxRepository
import uz.ttpu.inventar.domain.sync.OutboxType
import uz.ttpu.inventar.domain.sync.RejectedWrite
import kotlin.time.Clock
import kotlin.uuid.Uuid

class OutboxRepositoryImpl(
    private val local: LocalDatabase,
    private val clock: Clock = Clock.System,
) : OutboxRepository {
    private val q get() = local.queries

    override fun pendingCount(): Flow<Long> = q.pendingCount().asFlow().mapToOne(Dispatchers.Default)

    override fun rejected(): Flow<List<RejectedWrite>> = q.rejected().asFlow().mapToList(Dispatchers.Default)
        .map { rows -> rows.map { RejectedWrite(it.clientId, it.type, it.lastError, it.payload) } }

    override suspend fun enqueue(type: OutboxType, dedupeKey: String, payloadJson: String): String =
        withContext(Dispatchers.Default) { enqueueSync(type, dedupeKey, payloadJson) }

    /** Non-suspending so it can run inside a database transaction together with the data write. */
    fun enqueueSync(type: OutboxType, dedupeKey: String, payloadJson: String): String {
        val clientId = Uuid.random().toString()
        q.enqueue(clientId, dedupeKey, type.wire, payloadJson, clock.now().toEpochMilliseconds())
        return clientId
    }

    /** Same client UUID: if the server did apply it after all, the retry is a no-op there. */
    override suspend fun retry(clientId: String) {
        withContext(Dispatchers.Default) { q.markState("PENDING", null, clientId) }
    }

    override suspend fun discard(clientId: String) {
        withContext(Dispatchers.Default) { q.removeSent(clientId) }
    }
}
