package uz.ttpu.inventar.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.local.db.Count_result
import uz.ttpu.inventar.data.local.db.Expected_item
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.domain.counting.CountEntry
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.counting.CountingRepository
import uz.ttpu.inventar.domain.counting.CountingSession
import uz.ttpu.inventar.domain.counting.ExpectedItem
import uz.ttpu.inventar.domain.counting.RoomLine
import uz.ttpu.inventar.domain.counting.RoomProgress
import uz.ttpu.inventar.domain.counting.RoomSheet
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.sync.OutboxType
import kotlin.io.encoding.Base64
import kotlin.time.Clock

class CountingRepositoryImpl(
    private val api: CountingApi,
    private val local: LocalDatabase,
    private val outbox: OutboxRepositoryImpl,
    private val clock: Clock = Clock.System,
) : CountingRepository {
    private val q get() = local.queries
    private val io = Dispatchers.Default

    override suspend fun refreshSessions(): Result<List<CountingSession>> = api.sessions().map { list ->
        withContext(io) {
            val downloaded = q.sessions().executeAsList().associateBy { it.id }
            list.map { CountingSession(it.id, it.name, it.startsOn, it.endsOn, it.isChair, it.id in downloaded) }
        }
    }

    override fun localSessions(): Flow<List<CountingSession>> = q.sessions().asFlow().mapToList(io).map { rows ->
        rows.map { CountingSession(it.id, it.name, it.startsOn, it.endsOn, it.isChair != 0L, downloaded = true) }
    }

    /**
     * FT-9.5: replaces the session's rooms and expected list in one transaction, so a half-finished
     * download never leaves a half list. Results already counted on this phone are kept.
     */
    override suspend fun download(sessionId: String): Result<Int> = api.sessionPackage(sessionId).map { p ->
        withContext(io) {
            local.db.transaction {
                q.deleteSessionRooms(sessionId)
                q.deleteSessionItems(sessionId)
                val s = p.session
                q.upsertSession(uz.ttpu.inventar.data.local.db.Counting_session(s.id, s.name, s.startsOn, s.endsOn, if (s.isChair) 1 else 0, clock.now().toEpochMilliseconds()))
                p.rooms.forEach { q.insertRoom(uz.ttpu.inventar.data.local.db.Room(sessionId, it.id, it.name, it.building, 0)) }
                p.items.forEach {
                    q.insertExpected(Expected_item(sessionId, it.itemId, it.roomId, it.name, it.inventoryNumber, it.serialNumber, it.status.name))
                }
            }
            p.items.size
        }
    }

    override fun rooms(sessionId: String): Flow<List<RoomProgress>> = q.roomsWithProgress(sessionId).asFlow().mapToList(io).map { rows ->
        rows.map { RoomProgress(it.id, it.name, it.building, it.expected.toInt(), it.found.toInt(), it.finished != 0L) }
    }

    override fun roomSheet(sessionId: String, roomId: String): Flow<RoomSheet?> = combine(
        rooms(sessionId).map { list -> list.firstOrNull { it.id == roomId } },
        q.expectedInRoom(sessionId, roomId).asFlow().mapToList(io),
        q.extrasInRoom(sessionId, roomId).asFlow().mapToList(io),
    ) { room, lines, extras ->
        room ?: return@combine null
        val mapped = lines.map { row ->
            val item = ExpectedItem(row.itemId, row.roomId, row.name, row.inventoryNumber, row.serialNumber, status(row.status))
            val entry = row.mark?.let { mark ->
                CountEntry(row.itemId, roomId, CountMark.valueOf(mark), condition(row.condition), row.comment, false, row.name, row.inventoryNumber)
            }
            RoomLine(item, entry)
        }
        RoomSheet(
            // Counts come from the same query as the lines, so header and list never disagree on screen
            // (the rooms query may emit a moment earlier or later than the lines query).
            room = room.copy(expected = mapped.size, found = mapped.count { it.entry?.mark == CountMark.EXPECTED }),
            lines = mapped,
            extras = extras.map { it.toEntry(sessionId) },
        )
    }

    override suspend fun room(sessionId: String, roomId: String): RoomProgress? = withContext(io) {
        q.roomsWithProgress(sessionId).executeAsList().firstOrNull { it.id == roomId }
            ?.let { RoomProgress(it.id, it.name, it.building, it.expected.toInt(), it.found.toInt(), it.finished != 0L) }
    }

    override suspend fun expected(sessionId: String, itemId: String): ExpectedItem? = withContext(io) {
        q.expectedById(sessionId, itemId).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun findByNumber(sessionId: String, number: String): List<ExpectedItem> = withContext(io) {
        val n = number.trim()
        if (n.length < 3) emptyList() else q.findByNumber(sessionId, n).executeAsList().map { it.toDomain() }
    }

    override suspend fun entry(sessionId: String, itemKey: String): CountEntry? = withContext(io) {
        q.resultByKey(sessionId, itemKey).executeAsOneOrNull()?.toEntry(sessionId)
    }

    override suspend fun record(
        sessionId: String,
        roomId: String,
        itemKey: String,
        mark: CountMark,
        condition: TechCondition,
        comment: String?,
        photo: ByteArray?,
    ) = withContext(io) {
        val now = clock.now()
        val cleanComment = comment?.trim()?.ifEmpty { null }
        val payload = buildJsonObject {
            put("sessionId", sessionId)
            put("roomId", roomId)
            if (itemKey.startsWith(UNKNOWN_PREFIX)) put("code", itemKey.removePrefix(UNKNOWN_PREFIX)) else put("itemId", itemKey)
            put("mark", mark.name)
            put("condition", condition.name)
            cleanComment?.let { put("comment", it) }
            photo?.let { put("photoJpegBase64", Base64.encode(it)) }
            put("scannedAt", now.toString())
        }.toString()
        // Data + outbox in one transaction: a scan is never saved without being queued, or the reverse.
        local.db.transaction {
            // No new photo = keep the one taken earlier (editing the comment must not drop it).
            val keptPhoto = photo ?: q.resultByKey(sessionId, itemKey).executeAsOneOrNull()?.photo
            q.upsertResult(Count_result(sessionId, itemKey, roomId, mark.name, condition.name, cleanComment, keptPhoto, now.toEpochMilliseconds()))
            outbox.enqueueSync(OutboxType.COUNT_RESULT, "count:$sessionId:$itemKey", payload)
        }
    }

    override suspend fun finishRoom(sessionId: String, roomId: String) = withContext(io) {
        local.db.transaction {
            q.setRoomFinished(1, sessionId, roomId)
            val payload = buildJsonObject {
                put("sessionId", sessionId)
                put("roomId", roomId)
                put("finishedAt", clock.now().toString())
            }.toString()
            outbox.enqueueSync(OutboxType.ROOM_FINISHED, "room:$sessionId:$roomId", payload)
        }
    }

    private fun Expected_item.toDomain() = ExpectedItem(itemId, roomId, name, inventoryNumber, serialNumber, status(status))

    private fun Count_result.toEntry(sessionId: String): CountEntry {
        val item = if (itemKey.startsWith(UNKNOWN_PREFIX)) null else q.expectedById(sessionId, itemKey).executeAsOneOrNull()
        return CountEntry(
            itemKey, roomId, CountMark.valueOf(mark), condition(condition), comment, photo != null,
            title = item?.name ?: itemKey.removePrefix(UNKNOWN_PREFIX),
            inventoryNumber = item?.inventoryNumber,
        )
    }

    private fun status(raw: String) = AccountStatus.entries.firstOrNull { it.name == raw } ?: AccountStatus.IN_USE
    private fun condition(raw: String?) = TechCondition.entries.firstOrNull { it.name == raw } ?: TechCondition.GOOD

    private companion object {
        const val UNKNOWN_PREFIX = "code:"
    }
}
