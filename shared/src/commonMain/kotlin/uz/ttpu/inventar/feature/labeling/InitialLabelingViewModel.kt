package uz.ttpu.inventar.feature.labeling

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.labeling.ExtraObject
import uz.ttpu.inventar.domain.labeling.InitialLabelingDraftStore
import uz.ttpu.inventar.domain.labeling.InitialLabelingSession
import uz.ttpu.inventar.domain.labeling.LinkResult
import uz.ttpu.inventar.domain.labeling.RoomInfo
import uz.ttpu.inventar.domain.scan.CameraDebouncer
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.network.InitialLabelingAcceptedDto
import uz.ttpu.inventar.network.InitialLabelingApi
import uz.ttpu.inventar.network.InitialLabelingResultDto
import uz.ttpu.inventar.network.ExtraObjectDto
import uz.ttpu.inventar.network.ItemApi
import uz.ttpu.inventar.network.LabelLinkDto
import uz.ttpu.inventar.network.asAppError
import uz.ttpu.inventar.platform.ScanFeedback
import kotlin.uuid.Uuid

enum class LabelingStep {
    /** Scan the room plate first (TZ §12.2 step 3). */
    SCAN_ROOM,
    LOADING_ROOM,

    /** Stick a new label on the next object and scan it. */
    SCAN_LABEL,

    /** A label was scanned: find its record or mark it as an extra object. */
    LINK_LABEL,

    /** Review links, extras and missing before sending. */
    REVIEW,
    SUBMITTING,
    DONE,
}

/** Last notable event, shown as a banner. */
sealed class LabelingNotice {
    data class Linked(val item: ItemSummary) : LabelingNotice()
    data class ItemAlreadyLinked(val item: ItemSummary, val toLabel: String) : LabelingNotice()
    data class LabelAlreadyUsed(val labelId: String) : LabelingNotice()
    data object NotARoom : LabelingNotice()
    data object NotALabel : LabelingNotice()
    data object Foreign : LabelingNotice()

    /** D37: an unsent room from before an app restart was restored. */
    data object DraftRestored : LabelingNotice()
}

data class InitialLabelingUiState(
    val step: LabelingStep = LabelingStep.SCAN_ROOM,
    val room: RoomInfo? = null,
    val pendingLabel: String? = null,
    val query: String = "",
    /** Candidates for the pending label: this room's unlinked records, or search hits. */
    val candidates: List<ItemSummary> = emptyList(),
    val searchingServer: Boolean = false,
    val linkedCount: Int = 0,
    val expectedCount: Int = 0,
    val links: List<Pair<String, ItemSummary>> = emptyList(),
    val extras: List<ExtraObject> = emptyList(),
    val missing: List<ItemSummary> = emptyList(),
    val notice: LabelingNotice? = null,
    val accepted: InitialLabelingAcceptedDto? = null,
    val error: AppError? = null,
)

/**
 * K2.4 initial labeling mode (FT-1.5, TZ §12.2). Room by room:
 * scan room → (scan label → link record | mark extra)* → review → send one batch.
 *
 * The batch is sent once per room with a client UUID; a failed send keeps everything on screen
 * and can be retried with the same UUID. Durable offline storage arrives with the outbox (K4.3).
 */
class InitialLabelingViewModel(
    private val api: InitialLabelingApi,
    private val items: ItemApi,
    private val parser: QrParser,
    private val feedback: ScanFeedback,
    private val drafts: InitialLabelingDraftStore,
) : ViewModel() {

    private val _state = MutableStateFlow(InitialLabelingUiState())
    val state: StateFlow<InitialLabelingUiState> = _state.asStateFlow()

    private var session: InitialLabelingSession? = null
    private var clientId: String? = null
    private val debouncer = CameraDebouncer()

    init {
        // D37: resume an unsent room (app was killed, phone restarted, battery died).
        drafts.load()?.let { draft ->
            session = InitialLabelingSession.fromDraft(draft)
            clientId = draft.clientId
            afterChange(LabelingNotice.DraftRestored, step = LabelingStep.SCAN_LABEL)
        }
    }

    /** Throw away an unsent room on purpose (e.g. wrong room). */
    fun discardRoom() {
        drafts.clear()
        startNextRoom()
    }

    fun onCameraCode(text: String) {
        if (!debouncer.isRepeat(text)) onScan(RawScan(text, ScanSource.CAMERA))
    }

    fun onScan(scan: RawScan) {
        val target = parser.parse(scan.text)
        when (_state.value.step) {
            LabelingStep.SCAN_ROOM -> when (target) {
                is ScanTarget.Room -> openRoom(target.id)
                null -> notice(LabelingNotice.Foreign, ok = false)
                else -> notice(LabelingNotice.NotARoom, ok = false)
            }
            LabelingStep.SCAN_LABEL, LabelingStep.LINK_LABEL -> when (target) {
                is ScanTarget.Item -> labelScanned(target.id)
                // Scanning another room plate while in a room is a mistake, not a room switch: finish this room first.
                is ScanTarget.Room -> notice(LabelingNotice.NotALabel, ok = false)
                else -> notice(LabelingNotice.Foreign, ok = false)
            }
            else -> Unit
        }
    }

    fun onQueryChanged(query: String) = _state.update { st ->
        val s = session ?: return@update st
        st.copy(query = query, candidates = if (query.isBlank()) s.unlinkedExpected() else s.search(query))
    }

    /** Object was moved here from another room: look the number up across the whole database. */
    fun searchEverywhere() {
        val q = _state.value.query.trim()
        if (q.isEmpty()) return
        _state.update { it.copy(searchingServer = true, error = null) }
        viewModelScope.launch {
            items.findByNumber(q).fold(
                onSuccess = { found -> _state.update { it.copy(searchingServer = false, candidates = found) } },
                onFailure = { e -> _state.update { it.copy(searchingServer = false, error = e.asAppError()) } },
            )
        }
    }

    fun link(item: ItemSummary) {
        val s = session ?: return
        val label = _state.value.pendingLabel ?: return
        when (val r = s.link(label, item)) {
            is LinkResult.Linked -> { feedback.success(); afterChange(LabelingNotice.Linked(item)) }
            is LinkResult.ItemAlreadyLinked -> notice(LabelingNotice.ItemAlreadyLinked(r.item, r.toLabel), ok = false)
            is LinkResult.LabelAlreadyUsed -> notice(LabelingNotice.LabelAlreadyUsed(r.labelId), ok = false)
        }
    }

    fun markExtra(description: String) {
        val s = session ?: return
        val label = _state.value.pendingLabel ?: return
        if (description.isBlank()) return
        s.addExtra(label, description)?.let { notice(LabelingNotice.LabelAlreadyUsed(label), ok = false); return }
        feedback.success()
        afterChange(notice = null)
    }

    fun cancelPendingLabel() = _state.update { it.copy(step = LabelingStep.SCAN_LABEL, pendingLabel = null, query = "") }

    fun undo(labelId: String) {
        session?.undo(labelId)
        afterChange(notice = null, keepStep = true)
    }

    fun review() = _state.update { it.copy(step = LabelingStep.REVIEW, missing = session?.missing().orEmpty()) }

    fun backToScanning() = _state.update { it.copy(step = LabelingStep.SCAN_LABEL) }

    fun submit() {
        val s = session ?: return
        val id = clientId ?: Uuid.random().toString().also { clientId = it; drafts.save(s.toDraft(it)) }
        val body = InitialLabelingResultDto(
            clientId = id,
            links = s.linked.map { (label, item) -> LabelLinkDto(label, item.id) },
            extras = s.extraObjects.map { ExtraObjectDto(it.labelId, it.description) },
            missingItemIds = s.missing().map { it.id },
        )
        _state.update { it.copy(step = LabelingStep.SUBMITTING, error = null) }
        viewModelScope.launch {
            api.submit(s.room.id, body).fold(
                onSuccess = { accepted ->
                    drafts.clear()
                    _state.update { it.copy(step = LabelingStep.DONE, accepted = accepted) }
                },
                onFailure = { e -> _state.update { it.copy(step = LabelingStep.REVIEW, error = e.asAppError()) } },
            )
        }
    }

    /** After DONE: next room. */
    fun startNextRoom() {
        session = null
        clientId = null
        debouncer.reset()
        _state.value = InitialLabelingUiState()
    }

    private fun openRoom(roomId: String) {
        _state.update { it.copy(step = LabelingStep.LOADING_ROOM, error = null, notice = null) }
        viewModelScope.launch {
            api.expected(roomId).fold(
                onSuccess = { dto ->
                    feedback.success()
                    session = InitialLabelingSession(dto.room, dto.items)
                    clientId = null
                    afterChange(notice = null, step = LabelingStep.SCAN_LABEL)
                },
                onFailure = { e ->
                    feedback.error()
                    _state.update { it.copy(step = LabelingStep.SCAN_ROOM, error = e.asAppError()) }
                },
            )
        }
    }

    private fun labelScanned(labelId: String) {
        val s = session ?: return
        if (s.isLabelUsed(labelId)) return notice(LabelingNotice.LabelAlreadyUsed(labelId), ok = false)
        feedback.success()
        _state.update {
            it.copy(step = LabelingStep.LINK_LABEL, pendingLabel = labelId, query = "", candidates = s.unlinkedExpected(), notice = null, error = null)
        }
    }

    private fun notice(n: LabelingNotice, ok: Boolean) {
        if (ok) feedback.success() else feedback.error()
        _state.update { it.copy(notice = n) }
    }

    private fun afterChange(notice: LabelingNotice?, step: LabelingStep = LabelingStep.SCAN_LABEL, keepStep: Boolean = false) {
        val s = session ?: return
        drafts.save(s.toDraft(clientId)) // every change is on disk before the UI shows it
        _state.update {
            it.copy(
                step = if (keepStep) it.step else step,
                room = s.room,
                pendingLabel = if (keepStep) it.pendingLabel else null,
                query = "",
                candidates = s.unlinkedExpected(),
                linkedCount = s.linked.size,
                expectedCount = s.expected.count { e -> !e.alreadyLabeled },
                links = s.linked.toList(),
                extras = s.extraObjects,
                missing = s.missing(),
                notice = notice,
            )
        }
    }
}
