package uz.ttpu.inventar.presentation.acceptance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.movement.PendingAcceptance
import uz.ttpu.inventar.domain.movement.MovementRepository
import uz.ttpu.inventar.domain.movement.OneTimeCode
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.signing.SignOutcome
import uz.ttpu.inventar.domain.signing.SignPurpose
import uz.ttpu.inventar.domain.signing.SigningFlow
import kotlin.uuid.Uuid

enum class AcceptanceMode { VIEW, CONFIRM, REJECT, SIGNING }

data class AcceptanceUiState(
    val loading: Boolean = true,
    val pending: List<PendingAcceptance> = emptyList(),
    val selected: PendingAcceptance? = null,
    val mode: AcceptanceMode = AcceptanceMode.VIEW,
    val otp: OneTimeCode? = null,
    val code: String = "",
    val reason: String = "",
    val busy: Boolean = false,
    val error: AppError? = null,
    /** Last finished action, for a short confirmation message. */
    val lastDone: Pair<PendingAcceptance, Boolean>? = null,
    /** K5.1: E-IMZO Mobile is installed, so "Sign with E-IMZO" is offered next to the code. */
    val eimzoAvailable: Boolean = false,
    /** K5.1: last E-IMZO attempt ended without a signature (cancelled / expired / app missing). */
    val signOutcome: SignOutcome? = null,
) {
    val canConfirm: Boolean get() = !busy && otp != null && code.length == CODE_LENGTH
    val canReject: Boolean get() = !busy && reason.trim().length >= MIN_REASON

    companion object {
        const val CODE_LENGTH = 6
        const val MIN_REASON = 5
    }
}

/**
 * K3.1 recipient side (FT-5.3, FT-5.4, FT-14.2): items issued to me wait here.
 * Confirm with a one-time code (E-IMZO in M5), or reject with a reason → item returns to the warehouse.
 * Until confirmed, the item stays "Yo'lda" and the warehouse remains responsible.
 */
class AcceptanceViewModel(
    private val api: MovementRepository,
    private val signing: SigningFlow? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(AcceptanceUiState(eimzoAvailable = signing?.available() == true))
    val state: StateFlow<AcceptanceUiState> = _state.asStateFlow()
    private var clientId: String? = null

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            api.pendingAcceptances().fold(
                onSuccess = { list -> _state.update { it.copy(loading = false, pending = list) } },
                onFailure = { e -> _state.update { it.copy(loading = false, error = e.asAppError()) } },
            )
        }
    }

    fun select(item: PendingAcceptance) {
        clientId = null
        _state.update { it.copy(selected = item, mode = AcceptanceMode.VIEW, otp = null, code = "", reason = "", error = null) }
    }

    fun close() = _state.update { it.copy(selected = null, mode = AcceptanceMode.VIEW, otp = null, code = "", reason = "", error = null) }

    /** Step 1 of confirming: ask the server to send the one-time code. */
    fun startConfirm() {
        val sel = _state.value.selected ?: return
        _state.update { it.copy(mode = AcceptanceMode.CONFIRM, busy = true, error = null, code = "") }
        viewModelScope.launch {
            api.requestCode(sel.issueId).fold(
                onSuccess = { otp -> _state.update { it.copy(busy = false, otp = otp) } },
                onFailure = { e -> _state.update { it.copy(busy = false, error = e.asAppError()) } },
            )
        }
    }

    fun onCodeChanged(value: String) =
        _state.update { it.copy(code = value.filter(Char::isDigit).take(AcceptanceUiState.CODE_LENGTH), error = null) }

    fun confirm() {
        val s = _state.value
        val sel = s.selected ?: return
        if (!s.canConfirm) return
        send(sel, accepted = true) { id -> api.confirm(sel.issueId, s.code, id) }
    }

    /**
     * K5.1 / FT-5.3 "code **or ERI**": sign the acceptance in E-IMZO Mobile. The backend applies the
     * acceptance when it verifies the signature, so on SIGNED the item simply leaves the list.
     */
    fun confirmWithEimzo() {
        val flow = signing ?: return
        val sel = _state.value.selected ?: return
        val id = clientId ?: Uuid.random().toString().also { clientId = it }
        _state.update { it.copy(mode = AcceptanceMode.SIGNING, busy = true, error = null, signOutcome = null) }
        viewModelScope.launch {
            when (val outcome = flow.sign(SignPurpose.ACCEPTANCE, sel.issueId, id)) {
                SignOutcome.Signed -> {
                    clientId = null
                    _state.update { st ->
                        st.copy(
                            busy = false, pending = st.pending.filterNot { it.issueId == sel.issueId }, selected = null,
                            mode = AcceptanceMode.VIEW, lastDone = sel to true,
                        )
                    }
                }
                is SignOutcome.Failed -> _state.update { it.copy(busy = false, mode = AcceptanceMode.VIEW, error = outcome.error) }
                else -> _state.update { it.copy(busy = false, mode = AcceptanceMode.VIEW, signOutcome = outcome) }
            }
        }
    }

    fun startReject() = _state.update { it.copy(mode = AcceptanceMode.REJECT, error = null) }

    fun onReasonChanged(value: String) = _state.update { it.copy(reason = value) }

    fun reject() {
        val s = _state.value
        val sel = s.selected ?: return
        if (!s.canReject) return
        send(sel, accepted = false) { id -> api.reject(sel.issueId, s.reason.trim(), id) }
    }

    private fun send(sel: PendingAcceptance, accepted: Boolean, call: suspend (String) -> Result<Unit>) {
        val id = clientId ?: Uuid.random().toString().also { clientId = it }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            call(id).fold(
                onSuccess = {
                    clientId = null
                    _state.update { st ->
                        st.copy(
                            busy = false,
                            pending = st.pending.filterNot { it.issueId == sel.issueId },
                            selected = null,
                            mode = AcceptanceMode.VIEW,
                            otp = null,
                            code = "",
                            reason = "",
                            lastDone = sel to accepted,
                        )
                    }
                },
                // Wrong / expired code keeps the screen so the user can retype; same clientId on retry.
                onFailure = { e -> _state.update { it.copy(busy = false, error = e.asAppError(), code = "") } },
            )
        }
    }
}
