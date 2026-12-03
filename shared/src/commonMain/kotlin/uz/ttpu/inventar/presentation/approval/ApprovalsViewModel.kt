package uz.ttpu.inventar.presentation.approval

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.approval.Approval
import uz.ttpu.inventar.domain.approval.ApprovalRepository
import kotlin.uuid.Uuid

data class ApprovalsUiState(
    val loading: Boolean = true,
    val items: List<Approval> = emptyList(),
    /** Approval whose reject form is open. */
    val rejecting: Approval? = null,
    val reason: String = "",
    /** ID being sent right now; its buttons are disabled. */
    val busyId: String? = null,
    val error: AppError? = null,
    /** Last decision, for a short confirmation line: the approval and whether it was approved. */
    val lastDone: Pair<Approval, Boolean>? = null,
) {
    val canReject: Boolean get() = busyId == null && rejecting != null && reason.trim().length >= MIN_REASON

    companion object {
        const val MIN_REASON = 5
    }
}

/**
 * K3.4 / FT-14.2: all approval requests in one list; approve with one tap, reject with a reason.
 * Each request keeps its client UUID until the server answers, so a retry after a network
 * error is not applied twice (same idempotency rule as D52).
 */
class ApprovalsViewModel(private val repo: ApprovalRepository) : ViewModel() {

    private val _state = MutableStateFlow(ApprovalsUiState())
    val state: StateFlow<ApprovalsUiState> = _state.asStateFlow()
    private val clientIds = mutableMapOf<String, String>()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repo.pending().fold(
                onSuccess = { list -> _state.update { it.copy(loading = false, items = list) } },
                onFailure = { e -> _state.update { it.copy(loading = false, error = e.asAppError()) } },
            )
        }
    }

    /** FT-14.2: one tap. */
    fun approve(a: Approval) {
        if (_state.value.busyId != null) return
        decide(a, approved = true) { id -> repo.approve(a.id, id) }
    }

    fun startReject(a: Approval) = _state.update { it.copy(rejecting = a, reason = "", error = null) }
    fun cancelReject() = _state.update { it.copy(rejecting = null, reason = "") }
    fun onReason(value: String) = _state.update { it.copy(reason = value) }

    fun reject() {
        val s = _state.value
        val a = s.rejecting ?: return
        if (!s.canReject) return
        decide(a, approved = false) { id -> repo.reject(a.id, s.reason, id) }
    }

    private fun decide(a: Approval, approved: Boolean, call: suspend (String) -> Result<Unit>) {
        val clientId = clientIds.getOrPut(a.id) { Uuid.random().toString() }
        _state.update { it.copy(busyId = a.id, error = null) }
        viewModelScope.launch {
            call(clientId).fold(
                onSuccess = {
                    clientIds.remove(a.id)
                    _state.update { st ->
                        st.copy(busyId = null, items = st.items.filterNot { it.id == a.id }, rejecting = null, reason = "", lastDone = a to approved)
                    }
                },
                onFailure = { e -> _state.update { it.copy(busyId = null, error = e.asAppError()) } },
            )
        }
    }
}
