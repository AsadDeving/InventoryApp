package uz.ttpu.inventar.presentation.issue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.movement.EmployeeSummary
import uz.ttpu.inventar.domain.movement.IssueBasis
import uz.ttpu.inventar.domain.scan.CameraDebouncer
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.domain.item.ItemRepository
import uz.ttpu.inventar.domain.movement.IssueOrder
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.domain.movement.MovementRepository
import uz.ttpu.inventar.domain.movement.TransferOrder
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.platform.ScanFeedback
import kotlin.uuid.Uuid

enum class IssueStep { SCAN_ITEM, SCAN_ROOM, PICK_RECIPIENT, CONFIRM, SENDING, DONE }

sealed class IssueNotice {
    /** Only items in the warehouse can be issued (TZ §6.3: Omborda → Yo'lda). */
    data class NotInWarehouse(val status: AccountStatus) : IssueNotice()
    data object ExpectedItem : IssueNotice()
    data object ExpectedRoom : IssueNotice()
    data object Foreign : IssueNotice()
}

data class IssueUiState(
    val kind: MovementKind = MovementKind.ISSUE,
    val step: IssueStep = IssueStep.SCAN_ITEM,
    val reason: String = "",
    val loading: Boolean = false,
    val item: ItemCard? = null,
    val roomId: String? = null,
    val query: String = "",
    val employees: List<EmployeeSummary> = emptyList(),
    val recipient: EmployeeSummary? = null,
    val serviceLetterNumber: String = "",
    val isException: Boolean = false,
    val exceptionNote: String = "",
    val notice: IssueNotice? = null,
    val error: AppError? = null,
    val issuedCount: Int = 0,
) {
    val basis: IssueBasis
        get() = if (isException) IssueBasis(exceptionNote = exceptionNote) else IssueBasis(serviceLetterNumber = serviceLetterNumber.trim())
    val canSend: Boolean
        get() = step == IssueStep.CONFIRM && item != null && roomId != null && recipient != null &&
            (!kind.basisRequired() || basis.isValid)
}

/**
 * K3.1 warehouse side (FT-5.1, FT-5.2): scan item → scan room → pick recipient → basis → send.
 * The item becomes "Yo'lda"; responsibility stays with the warehouse until the recipient confirms (FT-5.3).
 */
class IssueViewModel(
    kind: MovementKind,
    private val items: ItemRepository,
    private val movements: MovementRepository,
    private val parser: QrParser,
    private val feedback: ScanFeedback,
) : ViewModel() {

    private val _state = MutableStateFlow(IssueUiState(kind = kind))
    val state: StateFlow<IssueUiState> = _state.asStateFlow()
    private val debouncer = CameraDebouncer()
    private var searchJob: Job? = null
    private var clientId: String? = null

    /** Pre-selects an item when transfer/issue is opened directly from an Item Card. */
    fun preloadItem(itemId: String) {
        val current = _state.value
        if (current.loading || current.item?.id == itemId || current.step != IssueStep.SCAN_ITEM) return
        loadItem(itemId)
    }

    fun onCameraCode(text: String) {
        if (!debouncer.isRepeat(text)) onScan(RawScan(text, ScanSource.CAMERA))
    }

    fun onScan(scan: RawScan) {
        if (_state.value.loading) return
        val target = parser.parse(scan.text)
        when (_state.value.step) {
            IssueStep.SCAN_ITEM -> when (target) {
                is ScanTarget.Item -> loadItem(target.id)
                null -> warn(IssueNotice.Foreign)
                else -> warn(IssueNotice.ExpectedItem)
            }
            IssueStep.SCAN_ROOM -> when (target) {
                is ScanTarget.Room -> {
                    feedback.success()
                    _state.update { it.copy(step = IssueStep.PICK_RECIPIENT, roomId = target.id, notice = null) }
                }
                null -> warn(IssueNotice.Foreign)
                else -> warn(IssueNotice.ExpectedRoom)
            }
            else -> Unit
        }
    }

    /** Searches after a short pause while typing; at least 2 characters. */
    fun onQueryChanged(query: String) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _state.update { it.copy(employees = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            movements.searchEmployees(query.trim()).fold(
                onSuccess = { list -> _state.update { it.copy(employees = list, error = null) } },
                onFailure = { e -> _state.update { it.copy(error = e.asAppError()) } },
            )
        }
    }

    fun pickRecipient(employee: EmployeeSummary) =
        _state.update { it.copy(recipient = employee, step = IssueStep.CONFIRM, employees = emptyList(), query = "") }

    fun onServiceLetterChanged(value: String) = _state.update { it.copy(serviceLetterNumber = value) }
    fun onExceptionChanged(isException: Boolean) = _state.update { it.copy(isException = isException) }
    fun onReasonChanged(value: String) = _state.update { it.copy(reason = value) }
    fun onExceptionNoteChanged(value: String) = _state.update { it.copy(exceptionNote = value) }

    /** Go back one step without losing what was entered. */
    fun back() = _state.update {
        when (it.step) {
            IssueStep.SCAN_ROOM -> it.copy(step = IssueStep.SCAN_ITEM, item = null)
            IssueStep.PICK_RECIPIENT -> it.copy(step = IssueStep.SCAN_ROOM, roomId = null)
            IssueStep.CONFIRM -> it.copy(step = IssueStep.PICK_RECIPIENT, recipient = null)
            else -> it
        }
    }

    fun send() {
        val s = _state.value
        if (!s.canSend) return
        val id = clientId ?: Uuid.random().toString().also { clientId = it }
        _state.update { it.copy(step = IssueStep.SENDING, error = null) }
        viewModelScope.launch {
            when (s.kind) {
                MovementKind.ISSUE -> movements.issue(IssueOrder(id, s.item!!.id, s.roomId!!, s.recipient!!.id, s.basis))
                MovementKind.TRANSFER -> movements.transfer(TransferOrder(id, s.item!!.id, s.roomId!!, s.recipient!!.id, s.reason))
            }.fold(
                onSuccess = {
                    feedback.success()
                    clientId = null
                    _state.update { it.copy(step = IssueStep.DONE, issuedCount = it.issuedCount + 1) }
                },
                onFailure = { e ->
                    feedback.warning()
                    _state.update { it.copy(step = IssueStep.CONFIRM, error = e.asAppError()) } // retry keeps clientId
                },
            )
        }
    }

    /** After DONE: next item; the room and basis are often the same, so keep them. */
    fun next() = _state.update {
        IssueUiState(
            kind = it.kind,
            issuedCount = it.issuedCount,
            serviceLetterNumber = it.serviceLetterNumber,
            isException = it.isException,
            exceptionNote = it.exceptionNote,
        )
    }

    private fun loadItem(id: String) {
        _state.update { it.copy(loading = true, notice = null, error = null) }
        viewModelScope.launch {
            items.card(id).fold(
                onSuccess = { card ->
                    if (!_state.value.kind.allows(card.status)) {
                        feedback.error()
                        _state.update { it.copy(loading = false, notice = IssueNotice.NotInWarehouse(card.status)) }
                    } else {
                        feedback.success()
                        _state.update { it.copy(loading = false, item = card, step = IssueStep.SCAN_ROOM) }
                    }
                },
                onFailure = { e ->
                    feedback.error()
                    _state.update { it.copy(loading = false, error = e.asAppError()) }
                },
            )
        }
    }

    private fun warn(notice: IssueNotice) {
        feedback.error()
        _state.update { it.copy(notice = notice) }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
