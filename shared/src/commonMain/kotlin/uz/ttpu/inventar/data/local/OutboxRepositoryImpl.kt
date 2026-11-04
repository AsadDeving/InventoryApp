package uz.ttpu.inventar.data.local

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.ttpu.inventar.domain.sync.OutboxRepository
import uz.ttpu.inventar.domain.sync.OutboxType
import uz.ttpu.inventar.domain.sync.SyncConflict
import kotlin.time.Clock
import kotlin.uuid.Uuid

class OutboxRepositoryImpl(
    private val local: LocalDatabase,
    private val clock: Clock = Clock.System,
) : OutboxRepository {
    private val q get() = local.queries

    override fun pendingCount(): Flow<Long> = q.pendingCount().asFlow().mapToOne(Dispatchers.Default)

    override fun conflicts(): Flow<List<SyncConflict>> = q.conflicts().asFlow().mapToList(Dispatchers.Default)
        .map { rows -> rows.map { SyncConflict(it.clientId, it.type, it.lastError, it.payload) } }

    override suspend fun enqueue(type: OutboxType, dedupeKey: String, payloadJson: String): String = enqueueSync(type, dedupeKey, payloadJson)

    /** Non-suspending so it can run inside a database transaction together with the data write. */
    fun enqueueSync(type: OutboxType, dedupeKey: String, payloadJson: String): String {
        val clientId = Uuid.random().toString()
        q.enqueue(clientId, dedupeKey, type.wire, payloadJson, clock.now().toEpochMilliseconds())
        return clientId
    }

    /**
     * FT-9.7: the chair decides. "Keep mine" re-sends the member's value as an explicit override;
     * "accept server" just drops ours. Either way a resolution record goes to the server so the
     * audit trail (FT-6.6) shows who decided.
     */
    override suspend fun resolve(clientId: String, keepMine: Boolean) {
        local.db.transaction {
            val row = q.outboxByClientId(clientId).executeAsOneOrNull() ?: return@transaction
            val payload = buildJsonObject {
                put("conflictClientId", clientId)
                put("decision", if (keepMine) "KEEP_MINE" else "ACCEPT_SERVER")
                put("original", row.payload)
            }.toString()
            q.removeSent(clientId)
            enqueueSync(OutboxType.CONFLICT_RESOLUTION, "resolve:$clientId", payload)
        }
    }
}
