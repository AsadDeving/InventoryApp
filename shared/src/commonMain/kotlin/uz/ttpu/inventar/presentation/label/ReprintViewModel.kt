package uz.ttpu.inventar.presentation.label

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.domain.label.LabelTemplate
import uz.ttpu.inventar.domain.sync.OutboxRepository
import uz.ttpu.inventar.domain.sync.OutboxType
import uz.ttpu.inventar.platform.LabelPrinter
import uz.ttpu.inventar.platform.PrinterInfo
import uz.ttpu.inventar.platform.SecureStore
import kotlin.uuid.Uuid

data class ReprintUiState(
    val item: LabelContent? = null,
    val printers: List<PrinterInfo> = emptyList(),
    val selected: PrinterInfo? = null,
    val reason: String = "",
    val printing: Boolean = false,
    val done: Boolean = false,
    /** Printer error text (Bluetooth off, out of paper, out of range). */
    val failure: String? = null,
) {
    val canPrint: Boolean get() = item != null && selected != null && !printing && reason.trim().length >= MIN_REASON

    companion object {
        const val MIN_REASON = 5
    }
}

/**
 * K5.2 / FT-9.6: reprint a damaged label during counting on the portable Bluetooth printer.
 * The item ID — and so the QR — stays the same; the reason goes to the backend through the
 * outbox, so it works offline too. The last used printer is remembered.
 */
class ReprintViewModel(
    private val printer: LabelPrinter,
    private val template: LabelTemplate,
    private val outbox: OutboxRepository,
    private val store: SecureStore,
) : ViewModel() {
    private val _state = MutableStateFlow(ReprintUiState())
    val state: StateFlow<ReprintUiState> = _state.asStateFlow()

    fun start(item: LabelContent) {
        _state.value = ReprintUiState(item = item)
        refreshPrinters()
    }

    /** Call again after the Bluetooth permission is granted or a printer is paired. */
    fun refreshPrinters() {
        val list = printer.printers()
        val remembered = store.get(KEY_PRINTER)
        _state.update { it.copy(printers = list, selected = it.selected ?: list.firstOrNull { p -> p.address == remembered } ?: list.singleOrNull()) }
    }

    fun select(p: PrinterInfo) = _state.update { it.copy(selected = p) }
    fun onReason(value: String) = _state.update { it.copy(reason = value) }

    fun print() {
        val s = _state.value
        if (!s.canPrint) return
        val item = s.item!!
        val target = s.selected!!
        _state.update { it.copy(printing = true, failure = null) }
        viewModelScope.launch {
            printer.print(target.address, template.zpl(item).encodeToByteArray()).fold(
                onSuccess = {
                    store.put(KEY_PRINTER, target.address)
                    val payload = buildJsonObject {
                        put("itemId", item.itemId)
                        put("reason", s.reason.trim())
                    }.toString()
                    // Every reprint is its own event (never merged), so the dedupe key is unique.
                    outbox.enqueue(OutboxType.LABEL_REPRINT, "reprint:${item.itemId}:${Uuid.random()}", payload)
                    _state.update { it.copy(printing = false, done = true) }
                },
                onFailure = { e -> _state.update { it.copy(printing = false, failure = e.message ?: "printer error") } },
            )
        }
    }

    private companion object {
        const val KEY_PRINTER = "printer.address"
    }
}
