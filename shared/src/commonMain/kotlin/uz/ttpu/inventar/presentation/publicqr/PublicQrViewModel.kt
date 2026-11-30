package uz.ttpu.inventar.presentation.publicqr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.item.PublicItem
import uz.ttpu.inventar.domain.item.PublicItemRepository
import uz.ttpu.inventar.domain.scan.CameraDebouncer
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.ScanTarget

data class PublicQrUiState(
    val query: String = "",
    val loading: Boolean = false,
    val item: PublicItem? = null,
    val foreignCode: Boolean = false,
    val error: AppError? = null,
)

/**
 * Unauthenticated public QR lookup (`Mobile / QR ommaviy ko'rinish`, Figma 16:1364).
 * Accepts valid TTPU item QR URLs (`https://[domain]/a/{id}`, FT-4.2) via camera or manual entry.
 */
class PublicQrViewModel(
    private val repository: PublicItemRepository,
    private val parser: QrParser,
) : ViewModel() {

    private val _state = MutableStateFlow(PublicQrUiState())
    val state: StateFlow<PublicQrUiState> = _state.asStateFlow()
    private val debouncer = CameraDebouncer()

    fun onQueryChanged(value: String) {
        _state.update { it.copy(query = value, foreignCode = false, error = null) }
    }

    fun onCameraCode(raw: String) {
        if (debouncer.isRepeat(raw)) return
        lookupQrOrReject(raw)
    }

    fun submitQuery() {
        val raw = _state.value.query.trim()
        if (raw.isEmpty()) return
        if (raw.contains("://")) {
            lookupQrOrReject(raw)
        } else {
            fetch(raw)
        }
    }

    fun clear() {
        _state.value = PublicQrUiState()
    }

    private fun lookupQrOrReject(raw: String) {
        when (val target = parser.parse(raw)) {
            is ScanTarget.Item -> fetch(target.id)
            else -> _state.update { it.copy(loading = false, item = null, foreignCode = true, error = null) }
        }
    }

    private fun fetch(id: String) {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, foreignCode = false, error = null) }
        viewModelScope.launch {
            repository.lookup(id).fold(
                onSuccess = { loaded -> _state.update { it.copy(loading = false, item = loaded, error = null) } },
                onFailure = { err -> _state.update { it.copy(loading = false, item = null, error = err.asAppError()) } },
            )
        }
    }
}
