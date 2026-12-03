package uz.ttpu.inventar.presentation.counting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.counting.CountEntry
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.counting.CountRules
import uz.ttpu.inventar.domain.counting.CountingRepository
import uz.ttpu.inventar.domain.counting.CountingSession
import uz.ttpu.inventar.domain.counting.ExpectedItem
import uz.ttpu.inventar.domain.counting.RoomProgress
import uz.ttpu.inventar.domain.counting.RoomSheet
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.scan.CameraDebouncer
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.domain.sync.OutboxRepository
import uz.ttpu.inventar.domain.sync.RejectedWrite
import uz.ttpu.inventar.domain.sync.SyncScheduler
import uz.ttpu.inventar.platform.ScanFeedback

enum class CountingStep { SESSIONS, ROOMS, ROOM }

/** What the last scan did, for the coloured line under the camera (FT-9.6, FT-14.4). */
sealed class CountScanResult {
    data class Marked(val mark: CountMark, val title: String, val inventoryNumber: String?) : CountScanResult()

    /** FT-14.4: already counted in this session; not counted twice. */
    data class Duplicate(val title: String) : CountScanResult()

    /** FT-4.2: not our QR. */
    data object Foreign : CountScanResult()

    /** An item was scanned before a room was opened. */
    data object ScanRoomFirst : CountScanResult()
}

/** The bottom sheet where a counted item gets its condition, comment and photo (FT-9.5). */
data class EntryEditor(
    val itemKey: String,
    val title: String,
    val mark: CountMark,
    val condition: TechCondition,
    val comment: String,
    val photo: ByteArray?,
) {
    override fun equals(other: Any?) = other is EntryEditor && itemKey == other.itemKey && title == other.title && mark == other.mark &&
        condition == other.condition && comment == other.comment && photo?.size == other.photo?.size
    override fun hashCode() = listOf(itemKey, title, mark, condition, comment, photo?.size).hashCode()
}

data class CountingUiState(
    val step: CountingStep = CountingStep.SESSIONS,
    val loading: Boolean = true,
    val sessions: List<CountingSession> = emptyList(),
    val downloadingId: String? = null,
    val session: CountingSession? = null,
    val rooms: List<RoomProgress> = emptyList(),
    val sheet: RoomSheet? = null,
    val lastScan: CountScanResult? = null,
    /** Increases on every handled scan so the UI reacts to two identical results in a row. */
    val seq: Int = 0,
    val numberQuery: String = "",
    val numberMatches: List<ExpectedItem> = emptyList(),
    val editor: EntryEditor? = null,
    /** "N ta yuborilishi kutilmoqda" badge (K4.3). */
    val pendingUploads: Long = 0,
    val syncing: Boolean = false,
    /** Writes the server refused; shown with "retry" / "discard" (K4.3). */
    val rejected: List<RejectedWrite> = emptyList(),
    /** FT-9.7: last upload delivered this many conflicts to the chair. */
    val conflictsSent: Int = 0,
    val confirmFinish: Boolean = false,
    val error: AppError? = null,
) {
    /** FT-9.10 preview: expected items not yet found in the open room. */
    val missingInRoom: Int get() = sheet?.lines?.count { it.entry == null } ?: 0
}

/**
 * K4.2 counting flow (FT-9.5, FT-9.6), fully offline after the package download:
 * session → download package → scan the room QR → scan items. Expected items get a green tick;
 * items of another room and unknown labels get a yellow mark. Each scan is saved locally and
 * queued at once (the UI never waits on the network, FT-14.5); condition defaults to "soz" and
 * can be changed with comment and photo by tapping the line.
 */
class CountingViewModel(
    private val repo: CountingRepository,
    private val outbox: OutboxRepository,
    private val parser: QrParser,
    private val feedback: ScanFeedback,
    private val sync: SyncScheduler,
) : ViewModel() {

    private val _state = MutableStateFlow(CountingUiState())
    val state: StateFlow<CountingUiState> = _state.asStateFlow()
    private val debouncer = CameraDebouncer()
    private var roomsJob: Job? = null
    private var sheetJob: Job? = null

    init {
        viewModelScope.launch { outbox.pendingCount().collect { n -> _state.update { it.copy(pendingUploads = n) } } }
        viewModelScope.launch { outbox.rejected().collect { r -> _state.update { it.copy(rejected = r) } } }
        viewModelScope.launch {
            sync.status.collect { st -> _state.update { it.copy(syncing = st.syncing, conflictsSent = st.lastReport?.conflicts ?: it.conflictsSent) } }
        }
        refreshSessions()
    }

    // ---------- upload (K4.3) ----------

    fun syncNow() = sync.syncNow()
    fun retryRejected(w: RejectedWrite) { viewModelScope.launch { outbox.retry(w.clientId) } }
    fun discardRejected(w: RejectedWrite) { viewModelScope.launch { outbox.discard(w.clientId) } }

    // ---------- sessions ----------

    /** Server list when online; the downloaded sessions are always available offline. */
    fun refreshSessions() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val local = repo.localSessions().first()
            repo.refreshSessions().fold(
                onSuccess = { remote ->
                    val merged = remote + local.filter { l -> remote.none { it.id == l.id } }
                    _state.update { it.copy(loading = false, sessions = merged) }
                },
                onFailure = { e -> _state.update { it.copy(loading = false, sessions = local, error = if (local.isEmpty()) e.asAppError() else null) } },
            )
        }
    }

    fun openSession(session: CountingSession) {
        if (session.downloaded) return showRooms(session)
        _state.update { it.copy(downloadingId = session.id, error = null) }
        viewModelScope.launch {
            repo.download(session.id).fold(
                onSuccess = { showRooms(session.copy(downloaded = true)) },
                onFailure = { e -> _state.update { it.copy(downloadingId = null, error = e.asAppError()) } },
            )
        }
    }

    /** K4.4: a "session opened" notification (FT-13.9) lands here. */
    fun openSessionById(sessionId: String) {
        viewModelScope.launch {
            val s = _state.value.sessions.firstOrNull { it.id == sessionId }
                ?: repo.localSessions().first().firstOrNull { it.id == sessionId }
                ?: repo.refreshSessions().getOrNull()?.firstOrNull { it.id == sessionId }
            if (s != null) openSession(s) else _state.update { it.copy(error = AppError.NotFound) }
        }
    }

    fun downloadAgain() {
        val s = _state.value.session ?: return
        openSession(s.copy(downloaded = false))
    }

    private fun showRooms(session: CountingSession) {
        _state.update { it.copy(step = CountingStep.ROOMS, session = session, downloadingId = null, sheet = null, lastScan = null) }
        roomsJob?.cancel()
        roomsJob = viewModelScope.launch { repo.rooms(session.id).collect { r -> _state.update { it.copy(rooms = r) } } }
    }

    fun back() {
        when (_state.value.step) {
            CountingStep.ROOM -> {
                sheetJob?.cancel()
                _state.update { it.copy(step = CountingStep.ROOMS, sheet = null, editor = null, lastScan = null, numberQuery = "", numberMatches = emptyList()) }
            }
            CountingStep.ROOMS -> {
                roomsJob?.cancel()
                _state.update { it.copy(step = CountingStep.SESSIONS, session = null, rooms = emptyList()) }
                refreshSessions()
            }
            CountingStep.SESSIONS -> Unit
        }
    }

    // ---------- rooms ----------

    fun openRoom(roomId: String) {
        val session = _state.value.session ?: return
        sheetJob?.cancel()
        _state.update { it.copy(step = CountingStep.ROOM, editor = null, lastScan = null, confirmFinish = false) }
        sheetJob = viewModelScope.launch {
            repo.roomSheet(session.id, roomId).collect { sheet ->
                if (sheet == null) _state.update { it.copy(error = AppError.NotFound, step = CountingStep.ROOMS) }
                else _state.update { it.copy(sheet = sheet) }
            }
        }
    }

    fun askFinishRoom() = _state.update { it.copy(confirmFinish = true) }
    fun cancelFinishRoom() = _state.update { it.copy(confirmFinish = false) }

    /** Missing items are not sent one by one: the server derives them from the expected list (FT-9.10). */
    fun finishRoom() {
        val s = _state.value
        val session = s.session ?: return
        val room = s.sheet?.room ?: return
        viewModelScope.launch {
            repo.finishRoom(session.id, room.id)
            _state.update { it.copy(confirmFinish = false) }
            back()
        }
    }

    // ---------- scanning ----------

    fun onCameraCode(text: String) {
        if (debouncer.isRepeat(text)) return
        handle(text)
    }

    fun onHardwareScan(scan: RawScan) = handle(scan.text)

    private fun handle(text: String) {
        val s = _state.value
        val session = s.session ?: return
        when (val target = parser.parse(text)) {
            is ScanTarget.Room -> {
                // FT-9.5: the room plate opens that room's list (also switches rooms mid-count).
                if (s.rooms.any { it.id == target.id }) {
                    feedback.success()
                    openRoom(target.id)
                } else {
                    feedback.error()
                    publish(CountScanResult.Foreign)
                }
            }
            is ScanTarget.Item -> {
                val roomId = s.sheet?.room?.id
                if (s.step != CountingStep.ROOM || roomId == null) {
                    feedback.warning()
                    publish(CountScanResult.ScanRoomFirst)
                } else {
                    viewModelScope.launch { countItem(session.id, roomId, target.id) }
                }
            }
            else -> {
                feedback.error()
                publish(CountScanResult.Foreign)
            }
        }
    }

    private suspend fun countItem(sessionId: String, roomId: String, itemId: String) {
        val expected = repo.expected(sessionId, itemId)
        val mark = CountRules.mark(roomId, expected)
        val key = if (expected == null) CountRules.unknownKey(itemId) else itemId
        val title = expected?.name ?: itemId
        val existing = repo.entry(sessionId, key)
        if (existing != null && existing.roomId == roomId) {
            // FT-14.4: duplicate scan warns and is not counted twice.
            feedback.warning()
            publish(CountScanResult.Duplicate(title))
            return
        }
        // Found in another room after being counted elsewhere: the latest place wins (moved during counting).
        repo.record(sessionId, roomId, key, mark, existing?.condition ?: TechCondition.GOOD, existing?.comment, null)
        if (mark == CountMark.EXPECTED) feedback.success() else feedback.warning()
        publish(CountScanResult.Marked(mark, title, expected?.inventoryNumber))
    }

    private fun publish(result: CountScanResult) = _state.update { it.copy(lastScan = result, seq = it.seq + 1) }

    // ---------- FT-9.6: items without a readable label ----------

    fun onNumberQuery(value: String) {
        _state.update { it.copy(numberQuery = value) }
        val session = _state.value.session ?: return
        viewModelScope.launch {
            val matches = repo.findByNumber(session.id, value)
            _state.update { if (it.numberQuery == value) it.copy(numberMatches = matches) else it }
        }
    }

    fun chooseByNumber(item: ExpectedItem) {
        val s = _state.value
        val session = s.session ?: return
        val roomId = s.sheet?.room?.id ?: return
        _state.update { it.copy(numberQuery = "", numberMatches = emptyList()) }
        viewModelScope.launch { countItem(session.id, roomId, item.itemId) }
    }

    // ---------- condition / comment / photo (FT-9.5) ----------

    fun edit(entry: CountEntry) = _state.update {
        it.copy(editor = EntryEditor(entry.itemKey, entry.title, entry.mark, entry.condition, entry.comment.orEmpty(), null))
    }

    fun onCondition(value: TechCondition) = _state.update { it.copy(editor = it.editor?.copy(condition = value)) }
    fun onComment(value: String) = _state.update { it.copy(editor = it.editor?.copy(comment = value)) }
    fun onPhoto(jpeg: ByteArray?) = _state.update { it.copy(editor = it.editor?.copy(photo = jpeg)) }
    fun closeEditor() = _state.update { it.copy(editor = null) }

    fun saveEditor() {
        val s = _state.value
        val e = s.editor ?: return
        val session = s.session ?: return
        val roomId = s.sheet?.room?.id ?: return
        viewModelScope.launch {
            repo.record(session.id, roomId, e.itemKey, e.mark, e.condition, e.comment, e.photo)
            _state.update { it.copy(editor = null) }
        }
    }
}
