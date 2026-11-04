package uz.ttpu.inventar.presentation.gate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.Today
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.gate.GateRepository
import uz.ttpu.inventar.domain.gate.GateRules
import uz.ttpu.inventar.domain.gate.GateVerdict
import uz.ttpu.inventar.domain.scan.CameraDebouncer
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.platform.ScanFeedback

data class GateUiState(
    val checking: Boolean = false,
    val verdict: GateVerdict? = null,
    /** A code that is not our item label (FT-4.2): shown red as "not our label". */
    val foreignCode: Boolean = false,
    val error: AppError? = null,
    /** Increases with every answer so the UI can restart its auto-dismiss timer. */
    val seq: Int = 0,
)

/**
 * K3.5 / FT-6.5 security gate: the guard scans the item's QR at the exit and sees a full-screen
 * green "permit valid until DD.MM.YYYY" or red "no permit". Sound and vibration follow the colour
 * (FT-14.4) so the guard does not have to read the screen.
 *
 * Needs the network: permits change during the day and must not be trusted from a cache.
 * Without a connection the screen says so (the guard falls back to the paper permit).
 */
class GateViewModel(
    private val repo: GateRepository,
    private val parser: QrParser,
    private val feedback: ScanFeedback,
    private val today: Today,
) : ViewModel() {

    private val _state = MutableStateFlow(GateUiState())
    val state: StateFlow<GateUiState> = _state.asStateFlow()
    private val debouncer = CameraDebouncer()
    private var job: Job? = null

    fun onCameraCode(text: String) {
        if (debouncer.isRepeat(text)) return
        onScan(text)
    }

    fun onHardwareScan(scan: RawScan) = onScan(scan.text)

    /** Typed inventory numbers are not accepted: the gate check is about the physical label. */
    fun onScan(text: String) {
        val target = parser.parse(text)
        if (target !is ScanTarget.Item) {
            feedback.error()
            _state.update { GateUiState(foreignCode = true, seq = it.seq + 1) }
            return
        }
        job?.cancel()
        _state.update { it.copy(checking = true, error = null, foreignCode = false) }
        job = viewModelScope.launch {
            repo.check(target.id).fold(
                onSuccess = { check ->
                    val verdict = GateRules.verdict(check, today.date())
                    if (verdict is GateVerdict.Allowed) feedback.success() else feedback.error()
                    _state.update { GateUiState(verdict = verdict, seq = it.seq + 1) }
                },
                onFailure = { e ->
                    feedback.warning()
                    _state.update { GateUiState(error = e.asAppError(), seq = it.seq + 1) }
                },
            )
        }
    }

    /** Back to "scan the next item". */
    fun dismiss() {
        debouncer.reset()
        _state.update { GateUiState(seq = it.seq) }
    }
}
