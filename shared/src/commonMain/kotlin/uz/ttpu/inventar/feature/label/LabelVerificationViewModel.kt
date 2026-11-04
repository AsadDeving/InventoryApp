package uz.ttpu.inventar.feature.label

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.label.LabelCheck
import uz.ttpu.inventar.domain.label.LabelVerifier
import uz.ttpu.inventar.domain.scan.CameraDebouncer
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.network.LabelApi
import uz.ttpu.inventar.network.LabelVerificationDto
import uz.ttpu.inventar.network.asAppError
import uz.ttpu.inventar.platform.ScanFeedback
import kotlin.uuid.Uuid

data class LabelVerificationUiState(
    val loadingQueue: Boolean = true,
    val queue: List<ItemSummary> = emptyList(),
    /** Item the warehouse worker is sticking a label on right now. */
    val current: ItemSummary? = null,
    val check: LabelCheck? = null,
    val submitting: Boolean = false,
    val verifiedCount: Int = 0,
    val error: AppError? = null,
)

/**
 * K2.3 / FT-4.5 — warehouse manager flow:
 * 1. pick an item from the "printed, not yet verified" queue (or just scan its label first);
 * 2. stick the label and scan it;
 * 3. if the ID matches, the item is marked "Markirovka qilingan" on the server and leaves the queue.
 *
 * Writes carry a client UUID (idempotency key). The offline outbox comes with K4.3; labeling
 * happens in the warehouse, which has Wi-Fi (TZ §9.3), so for now a failed send is shown and retried.
 */
class LabelVerificationViewModel(
    private val api: LabelApi,
    private val verifier: LabelVerifier,
    private val feedback: ScanFeedback,
) : ViewModel() {

    private val _state = MutableStateFlow(LabelVerificationUiState())
    val state: StateFlow<LabelVerificationUiState> = _state.asStateFlow()
    private val debouncer = CameraDebouncer()
    private var pendingClientId: String? = null
    private var lastScannedCode: String? = null

    init {
        refreshQueue()
    }

    fun refreshQueue() {
        _state.update { it.copy(loadingQueue = true, error = null) }
        viewModelScope.launch {
            api.queue().fold(
                onSuccess = { list -> _state.update { it.copy(loadingQueue = false, queue = list) } },
                onFailure = { e -> _state.update { it.copy(loadingQueue = false, error = e.asAppError()) } },
            )
        }
    }

    fun select(item: ItemSummary) {
        pendingClientId = null
        _state.update { it.copy(current = item, check = null, error = null) }
    }

    fun clearSelection() = _state.update { it.copy(current = null, check = null, error = null) }

    fun onCameraCode(text: String) {
        if (!debouncer.isRepeat(text)) onScan(RawScan(text, ScanSource.CAMERA))
    }

    fun onScan(scan: RawScan) {
        val s = _state.value
        if (s.submitting) return
        val current = s.current ?: return selectFromScan(scan.text)
        val check = verifier.check(current.id, scan.text)
        _state.update { it.copy(check = check, error = null) }
        if (check == LabelCheck.Match) submit(current, scan.text) else feedback.error()
    }

    /** Retry after a network error; reuses the same client UUID so the server can't double-count. */
    fun retry() {
        val s = _state.value
        val current = s.current ?: return
        if (s.check == LabelCheck.Match) submit(current, scannedCode = null)
    }

    /** Scanning before picking: select the queued item whose label was scanned (fewer taps, NFT-4.3). */
    private fun selectFromScan(text: String) {
        val id = verifier.itemId(text)
        val match = id?.let { scanned -> _state.value.queue.firstOrNull { it.id.equals(scanned, ignoreCase = true) } }
        if (match == null) {
            feedback.error()
            _state.update { it.copy(check = if (id == null) LabelCheck.Foreign else LabelCheck.WrongItem(id)) }
            return
        }
        select(match)
        _state.update { it.copy(check = LabelCheck.Match) }
        submit(match, text)
    }

    private fun submit(item: ItemSummary, scannedCode: String?) {
        val code = scannedCode ?: lastScannedCode ?: return
        lastScannedCode = code
        val clientId = pendingClientId ?: Uuid.random().toString().also { pendingClientId = it }
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            api.verify(item.id, LabelVerificationDto(scannedCode = code, clientId = clientId)).fold(
                onSuccess = {
                    feedback.success()
                    pendingClientId = null
                    _state.update { st ->
                        st.copy(
                            submitting = false,
                            queue = st.queue.filterNot { it.id == item.id },
                            verifiedCount = st.verifiedCount + 1,
                        )
                    }
                },
                onFailure = { e ->
                    feedback.warning()
                    _state.update { it.copy(submitting = false, error = e.asAppError()) }
                },
            )
        }
    }
}
