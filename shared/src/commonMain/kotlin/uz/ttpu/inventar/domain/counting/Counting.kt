package uz.ttpu.inventar.domain.counting

import kotlinx.coroutines.flow.Flow
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.TechCondition

/** FT-9.x: an annual or spot inventory session the user is a commission member of. */
data class CountingSession(
    val id: String,
    val name: String,
    /** YYYY-MM-DD */
    val startsOn: String,
    val endsOn: String,
    /** The chair resolves sync conflicts (FT-9.7). */
    val isChair: Boolean,
    /** True once the package (rooms + expected items) is on the phone. */
    val downloaded: Boolean,
)

data class RoomProgress(
    val id: String,
    val name: String,
    val building: String?,
    val expected: Int,
    val found: Int,
    val finished: Boolean,
)

/**
 * FT-9.6 marks: expected items get a green tick; items from another room or unknown codes get
 * a yellow mark and are reported separately.
 */
enum class CountMark { EXPECTED, OTHER_ROOM, UNKNOWN }

data class ExpectedItem(
    val itemId: String,
    val roomId: String,
    val name: String,
    val inventoryNumber: String,
    val serialNumber: String?,
    val status: AccountStatus,
)

/** What was recorded for one item (or unknown label) in this session. */
data class CountEntry(
    /** Item ID, or `code:<raw>` for a label the list doesn't know. */
    val itemKey: String,
    val roomId: String,
    val mark: CountMark,
    val condition: TechCondition,
    val comment: String?,
    val hasPhoto: Boolean,
    /** Display name: the item's name, or the raw code for an unknown label. */
    val title: String,
    val inventoryNumber: String?,
)

/** One line of the room's checklist: an expected item and, once scanned, its entry. */
data class RoomLine(val item: ExpectedItem, val entry: CountEntry?)

/** The room screen: expected list + extras (other room / unknown), FT-9.5/9.6. */
data class RoomSheet(val room: RoomProgress, val lines: List<RoomLine>, val extras: List<CountEntry>)

/** Pure counting rules shared by Android and iOS (FT-9.6). */
object CountRules {
    fun mark(currentRoomId: String, expected: ExpectedItem?): CountMark = when {
        expected == null -> CountMark.UNKNOWN
        expected.roomId == currentRoomId -> CountMark.EXPECTED
        else -> CountMark.OTHER_ROOM
    }

    fun unknownKey(rawCode: String) = "code:$rawCode"
}

/**
 * K4.1 / K4.2 offline counting store. Reads are local Flows (UI never waits on network, NFT-1.5);
 * every write lands in the database and the outbox in one transaction (FT-14.5).
 */
interface CountingRepository {
    /** Sessions assigned to me on the server, marked with whether they are already downloaded. */
    suspend fun refreshSessions(): Result<List<CountingSession>>
    fun localSessions(): Flow<List<CountingSession>>

    /** Downloads the session package before going out (FT-9.5). @return number of expected items. */
    suspend fun download(sessionId: String): Result<Int>

    fun rooms(sessionId: String): Flow<List<RoomProgress>>
    fun roomSheet(sessionId: String, roomId: String): Flow<RoomSheet?>
    suspend fun room(sessionId: String, roomId: String): RoomProgress?
    suspend fun expected(sessionId: String, itemId: String): ExpectedItem?

    /** FT-9.6: by inventory or serial number, for items without a readable label. */
    suspend fun findByNumber(sessionId: String, number: String): List<ExpectedItem>

    suspend fun entry(sessionId: String, itemKey: String): CountEntry?

    /** Records (or updates) a scanned item and queues it for upload. */
    suspend fun record(
        sessionId: String,
        roomId: String,
        itemKey: String,
        mark: CountMark,
        condition: TechCondition,
        comment: String?,
        photo: ByteArray?,
    )

    /** Marks a room counted and queues the "room finished" event (missing items are derived server-side). */
    suspend fun finishRoom(sessionId: String, roomId: String)
}
