package uz.ttpu.inventar.presentation.fault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.fault.FaultReceipt
import uz.ttpu.inventar.domain.fault.FaultReport
import uz.ttpu.inventar.domain.fault.FaultRepository
import uz.ttpu.inventar.domain.fault.Urgency
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemRepository
import kotlin.uuid.Uuid

enum class FaultStep { LOADING, FORM, SENDING, DONE }

data class FaultUiState(
    val step: FaultStep = FaultStep.LOADING,
    val item: ItemCard? = null,
    val description: String = "",
    val urgency: Urgency = Urgency.NORMAL,
    val photo: ByteArray? = null,
    val receipt: FaultReceipt? = null,
    /** Written-off items can't get repair tickets (FT-11.6: archived). */
    val writtenOff: Boolean = false,
    val error: AppError? = null,
) {
    val canSend: Boolean get() = step == FaultStep.FORM && item != null && !writtenOff && FaultReport.isValidDescription(description)

    // ByteArray has identity equals; compare by presence so StateFlow emits meaningfully.
    override fun equals(other: Any?): Boolean = other is FaultUiState && step == other.step && item == other.item &&
        description == other.description && urgency == other.urgency && (photo?.size == other.photo?.size) &&
        receipt == other.receipt && writtenOff == other.writtenOff && error == other.error
    override fun hashCode(): Int = listOf(step, item, description, urgency, photo?.size, receipt, writtenOff, error).hashCode()
}

/**
 * K3.3 / FT-7.1: report a fault from the item card (scan → card → "Nosozlik" = ≤ 3 taps, NFT-4.3).
 * Description is required; photo and urgency are optional. Retry reuses the client UUID.
 */
class FaultReportViewModel(
    private val items: ItemRepository,
    private val faults: FaultRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(FaultUiState())
    val state: StateFlow<FaultUiState> = _state.asStateFlow()
    private var clientId: String? = null

    fun start(itemId: String) {
        clientId = null
        _state.value = FaultUiState()
        viewModelScope.launch {
            items.card(itemId).fold(
                onSuccess = { card ->
                    _state.update { it.copy(step = FaultStep.FORM, item = card, writtenOff = card.status == AccountStatus.WRITTEN_OFF) }
                },
                onFailure = { e -> _state.update { it.copy(step = FaultStep.FORM, error = e.asAppError()) } },
            )
        }
    }

    fun onDescriptionChanged(value: String) = _state.update { it.copy(description = value, error = null) }
    fun onUrgencyChanged(value: Urgency) = _state.update { it.copy(urgency = value) }
    fun onPhoto(jpeg: ByteArray?) = _state.update { it.copy(photo = jpeg) }

    fun send() {
        val s = _state.value
        if (!s.canSend) return
        val id = clientId ?: Uuid.random().toString().also { clientId = it }
        _state.update { it.copy(step = FaultStep.SENDING, error = null) }
        viewModelScope.launch {
            faults.report(FaultReport(id, s.item!!.id, s.description, s.urgency, s.photo)).fold(
                onSuccess = { r -> _state.update { it.copy(step = FaultStep.DONE, receipt = r) } },
                onFailure = { e -> _state.update { it.copy(step = FaultStep.FORM, error = e.asAppError()) } },
            )
        }
    }
}
